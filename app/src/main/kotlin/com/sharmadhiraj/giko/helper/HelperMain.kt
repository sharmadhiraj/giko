package com.sharmadhiraj.giko.helper

import android.os.Looper
import java.io.File
import kotlin.concurrent.thread
import kotlin.system.exitProcess

/**
 * Runs outside the app, in a process started through Wireless debugging. It has the rights of the adb shell, which is what
 * allows a hidden screen, reading it and touching it.
 */
object HelperMain {
    private const val APK_CHECK_MILLIS = 30 * 60 * 1000L

    @JvmStatic
    fun main(args: Array<String>) {
        val port = args[0].toInt()
        val build = args[1]
        val token = System.getenv("TOKEN") ?: exitProcess(1)
        val apk = File(System.getenv("CLASSPATH") ?: exitProcess(1))
        Looper.prepareMainLooper()
        ShellProcess.prepare()
        thread(name = "server") {
            runCatching { HelperServer(port, token, build, PhoneControl()).serve() }.onFailure { it.printStackTrace() }
            exitProcess(1)
        }
        thread(name = "apk-check", isDaemon = true) {
            while (apk.exists()) Thread.sleep(APK_CHECK_MILLIS)
            exitProcess(0)
        }
        Looper.loop()
    }
}
