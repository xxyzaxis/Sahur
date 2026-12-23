// shared/src/iosCheck/kotlin/SahurNativeStub.kt
@file:OptIn(ExperimentalForeignApi::class)
@file:Suppress("UNUSED_PARAMETER", "FunctionName")

package com.sahur.app.native

import kotlinx.cinterop.ByteVar
import kotlinx.cinterop.CPointer
import kotlinx.cinterop.ExperimentalForeignApi

// The signatures the `sahur` cinterop generates from core_engine/include/sahur.h, for
// `-Psahur.ioscheck=true` only: a cinterop needs a Mac, compiling Kotlin for iOS does not. Never
// linked into anything; a real iOS build does not see this folder (shared/build.gradle.kts).

fun sahur_call(method: String?, args_json: String?): CPointer<ByteVar>? = null

fun sahur_free(s: CPointer<ByteVar>?) = Unit

fun sahur_version(): CPointer<ByteVar>? = null
