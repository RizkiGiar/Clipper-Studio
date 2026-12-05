package id.clipperstudio.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Environment
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.chaquo.python.Python
import com.chaquo.python.android.AndroidPlatform
import java.io.File

/** Menjalankan mesin Python (FastAPI + ffmpeg) di latar depan supaya render tidak dimatikan Android. */
class EngineService : Service() {
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        val nm = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL, "Mesin Clipper Studio", NotificationManager.IMPORTANCE_LOW)
            )
        }
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stop = PendingIntent.getService(
            this, 1, Intent(this, EngineService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val n: Notification = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle("Clipper Studio jalan")
            .setContentText("Mesin klip aktif. Tutup lewat tombol Stop kalau sudah selesai.")
            .setContentIntent(open)
            .addAction(0, "Stop", stop)
            .setOngoing(true)
            .build()
        val type = if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC else 0
        ServiceCompat.startForeground(this, 7, n, type)
        wakeLock = (getSystemService(Context.POWER_SERVICE) as PowerManager)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "ClipperStudio:engine").apply { acquire() }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            // Proses Python tidak bisa di-restart di proses yang sama: tutup semuanya.
            android.os.Process.killProcess(android.os.Process.myPid())
            return START_NOT_STICKY
        }
        if (!started) {
            started = true
            Thread({ boot() }, "engine-boot").start()
        }
        return START_STICKY
    }

    private fun boot() {
        try {
            val appDir = AssetSync.sync(this)
            if (!Python.isStarted()) Python.start(AndroidPlatform(this))
            val movies = getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: File(filesDir, "output")
            val err = Python.getInstance().getModule("android_main").callAttr(
                "start",
                appDir.absolutePath,
                applicationInfo.nativeLibraryDir,
                File(filesDir, "data").absolutePath,
                File(movies, "ClipperStudio").absolutePath,
                cacheDir.absolutePath,
                PORT,
            ).toString()
            bootError = err
        } catch (t: Throwable) {
            Log.e("ClipperStudio", "boot gagal", t)
            bootError = Log.getStackTraceString(t)
        }
    }

    override fun onDestroy() {
        wakeLock?.let { if (it.isHeld) it.release() }
        super.onDestroy()
    }

    companion object {
        const val PORT = 8765
        const val CHANNEL = "engine"
        const val ACTION_STOP = "id.clipperstudio.app.STOP"
        @Volatile var started = false
        @Volatile var bootError: String? = null
    }
}
