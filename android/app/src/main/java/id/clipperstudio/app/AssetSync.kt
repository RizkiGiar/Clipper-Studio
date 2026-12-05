package id.clipperstudio.app

import android.content.Context
import java.io.File

/** Salin assets/app (backend, ui, font, model) ke penyimpanan internal kalau versinya berubah. */
object AssetSync {
    fun sync(ctx: Context): File {
        val dest = File(ctx.filesDir, "app")
        val want = ctx.assets.open("app/VERSION").bufferedReader().use { it.readText().trim() }
        val stamp = File(dest, "VERSION")
        if (stamp.exists() && stamp.readText().trim() == want) return dest
        stamp.delete()
        File(dest, "backend").deleteRecursively()
        File(dest, "ui").deleteRecursively()
        copy(ctx, "app", dest)
        stamp.writeText(want)
        return dest
    }

    private fun copy(ctx: Context, path: String, target: File) {
        val children = ctx.assets.list(path) ?: emptyArray()
        if (children.isEmpty()) {
            target.parentFile?.mkdirs()
            ctx.assets.open(path).use { input -> target.outputStream().use { input.copyTo(it) } }
            return
        }
        target.mkdirs()
        for (c in children) {
            if (path == "app" && c == "VERSION") continue
            copy(ctx, "$path/$c", File(target, c))
        }
    }
}
