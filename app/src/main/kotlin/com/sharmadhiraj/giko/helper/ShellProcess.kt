package com.sharmadhiraj.giko.helper

import android.annotation.SuppressLint
import android.app.Application
import android.app.Instrumentation
import android.content.AttributionSource
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ApplicationInfo
import android.os.IBinder
import android.os.Process

/** Gives a bare shell process a usable [Context]. The approach comes from scrcpy (Apache-2.0). */
@SuppressLint("PrivateApi", "DiscouragedPrivateApi", "BlockedPrivateApi", "SoonBlockedPrivateApi")
object ShellProcess {
    const val PACKAGE = "com.android.shell"

    lateinit var context: Context
        private set

    fun prepare() {
        val threadClass = Class.forName("android.app.ActivityThread")
        val activityThread = threadClass.getDeclaredConstructor().apply { isAccessible = true }.newInstance()
        fun set(field: String, value: Any?) =
            threadClass.getDeclaredField(field).apply { isAccessible = true }.set(activityThread, value)
        set("sCurrentActivityThread", activityThread)
        set("mSystemThread", true)
        runCatching {
            set(
                "mConfigurationController",
                Class.forName("android.app.ConfigurationController")
                    .getDeclaredConstructor(Class.forName("android.app.ActivityThreadInternal"))
                    .apply { isAccessible = true }
                    .newInstance(activityThread),
            )
        }
        runCatching {
            val bindDataClass = Class.forName("android.app.ActivityThread\$AppBindData")
            val bindData = bindDataClass.getDeclaredConstructor().apply { isAccessible = true }.newInstance()
            bindDataClass.getDeclaredField("appInfo").apply { isAccessible = true }
                .set(bindData, ApplicationInfo().apply { packageName = PACKAGE })
            set("mBoundApplication", bindData)
        }
        val systemContext = threadClass.getDeclaredMethod("getSystemContext").invoke(activityThread) as Context
        context = ShellContext(systemContext)
        runCatching { set("mInitialApplication", Instrumentation.newApplication(Application::class.java, context)) }
    }

    fun systemService(name: String, stub: String): Any {
        val binder = Class.forName("android.os.ServiceManager").getMethod("getService", String::class.java).invoke(null, name)
        return Class.forName("$stub\$Stub").getMethod("asInterface", IBinder::class.java).invoke(null, binder)!!
    }

    private class ShellContext(base: Context) : ContextWrapper(base) {
        override fun getPackageName() = PACKAGE
        override fun getOpPackageName() = PACKAGE
        override fun getApplicationContext(): Context = this
        override fun createPackageContext(packageName: String, flags: Int): Context = this
        override fun getAttributionSource(): AttributionSource =
            AttributionSource.Builder(Process.SHELL_UID).setPackageName(PACKAGE).build()
    }
}
