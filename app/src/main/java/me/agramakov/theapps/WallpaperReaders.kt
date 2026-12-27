package me.agramakov.theapps

import android.annotation.SuppressLint
import android.app.WallpaperManager
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Point
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.IBinder
import android.os.ParcelFileDescriptor
import org.lsposed.hiddenapibypass.HiddenApiBypass
import rikka.shizuku.Shizuku
import rikka.shizuku.ShizukuBinderWrapper
import rikka.shizuku.SystemServiceHelper
import java.io.File
import java.lang.reflect.Method

/** A way to get at the picture of the wallpaper, which Android doesn't hand to ordinary apps. */
interface WallpaperReader {
    val title: String
    fun allowed(ctx: Context): Boolean
    /**
     * Writes the picture [to] a file. Returns which part of it is on a screen of each of [sizes], null where that isn't
     * known, or null if there is no picture.
     */
    fun read(ctx: Context, to: File, sizes: List<Point>): List<Rect?>?
}

private fun ParcelFileDescriptor.copy(to: File) = ParcelFileDescriptor.AutoCloseInputStream(this).use { from -> to.outputStream().use { from.copyTo(it) } }

/** With "All files access". Android then says nothing about the part that is shown. */
object FilesReader : WallpaperReader {
    override val title = "All files access"
    override fun allowed(ctx: Context) = Build.VERSION.SDK_INT >= 30 && runCatching { Environment.isExternalStorageManager() }.getOrDefault(false)

    @SuppressLint("MissingPermission")
    override fun read(ctx: Context, to: File, sizes: List<Point>): List<Rect?>? {
        (WallpaperManager.getInstance(ctx).getWallpaperFile(WallpaperManager.FLAG_SYSTEM) ?: return null).copy(to)
        return sizes.map { null }
    }
}

/** Through the Shizuku app, as Android's own shell: that may read the wallpaper and ask how it is cut, and the app needs no access to files. */
object ShizukuReader : WallpaperReader {
    override val title = "Shizuku"
    fun installed(ctx: Context) = runCatching { ctx.packageManager.getPackageInfo("moe.shizuku.privileged.api", 0) }.isSuccess
    fun running() = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
    override fun allowed(ctx: Context) = running() && runCatching { !Shizuku.isPreV11() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED }.getOrDefault(false)
    fun ask() { runCatching { Shizuku.requestPermission(1) } }

    /** Android's wallpaper service, called as the shell. Tests put their own there. */
    internal var service: () -> Any = {
        if (Build.VERSION.SDK_INT >= 28) HiddenApiBypass.addHiddenApiExemptions("Landroid/app/IWallpaperManager")
        val binder = ShizukuBinderWrapper(SystemServiceHelper.getSystemService("wallpaper"))
        Class.forName("android.app.IWallpaperManager\$Stub").getMethod("asInterface", IBinder::class.java).invoke(null, binder)!!
    }

    private fun method(on: Any, name: String): Method? = on.javaClass.methods.firstOrNull { it.name == name }?.apply { isAccessible = true }

    override fun read(ctx: Context, to: File, sizes: List<Point>): List<Rect?>? {
        val s = service(); val user = android.os.Process.myUid() / 100_000
        val get = method(s, "getWallpaperWithFeature") ?: throw NoSuchMethodException("getWallpaperWithFeature")
        // the order is always the same, but versions of Android have more or fewer of them
        val numbers = mutableListOf(WallpaperManager.FLAG_SYSTEM, user); val texts = mutableListOf<String?>("com.android.shell", null)
        val args = get.parameterTypes.map { t ->
            when (t) {
                String::class.java -> texts.removeFirstOrNull()
                Int::class.javaPrimitiveType -> numbers.removeFirstOrNull() ?: 0
                Boolean::class.javaPrimitiveType -> true
                Bundle::class.java -> Bundle()
                else -> null
            }
        }
        (get.invoke(s, *args.toTypedArray()) as ParcelFileDescriptor? ?: return null).copy(to)
        val parts = runCatching { method(s, "getBitmapCrops")?.invoke(s, sizes, WallpaperManager.FLAG_SYSTEM, false, user) as? List<*> }.getOrNull()
        return sizes.indices.map { parts?.getOrNull(it) as? Rect }
    }
}
