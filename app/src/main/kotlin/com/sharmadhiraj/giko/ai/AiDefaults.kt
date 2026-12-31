package com.sharmadhiraj.giko.ai

import com.sharmadhiraj.giko.BuildConfig

/**
 * What a fresh install starts with. Everything here can be changed in the app.
 * The key comes from "ai.key" in local.properties and only goes into debug builds, because anyone can read a key out of an APK.
 */
val DEFAULT_AI = AiSettings(provider = Provider.GEMINI, model = "gemini-flash-lite-latest", key = BuildConfig.AI_KEY)
