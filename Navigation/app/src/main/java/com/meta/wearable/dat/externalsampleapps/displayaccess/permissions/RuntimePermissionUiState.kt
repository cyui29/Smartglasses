/*
 * Copyright (c) Meta Platforms, Inc. and affiliates.
 * All rights reserved.
 *
 * This source code is licensed under the license found in the
 * LICENSE file in the root directory of this source tree.
 */

package com.meta.wearable.dat.externalsampleapps.displayaccess.permissions

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

enum class PermissionGrantState {
  NOT_REQUESTED,
  GRANTED,
  APPROXIMATE,
  DENIED,
  PERMANENTLY_DENIED,
}

data class RuntimePermissionUiState(
    val bluetooth: PermissionGrantState = PermissionGrantState.NOT_REQUESTED,
    val microphone: PermissionGrantState = PermissionGrantState.NOT_REQUESTED,
    val location: PermissionGrantState = PermissionGrantState.NOT_REQUESTED,
) {
  val canInitializeDat: Boolean
    get() =
        bluetooth == PermissionGrantState.GRANTED &&
            microphone == PermissionGrantState.GRANTED &&
            location != PermissionGrantState.NOT_REQUESTED &&
            location != PermissionGrantState.DENIED &&
            location != PermissionGrantState.PERMANENTLY_DENIED

  val hasPreciseLocation: Boolean
    get() = location == PermissionGrantState.GRANTED

  val needsUserAction: Boolean
    get() = !canInitializeDat || location == PermissionGrantState.APPROXIMATE
}

object RuntimePermissionReader {
  fun read(
      context: Context,
      activity: Activity? = null,
      wasRequested: Boolean = false,
  ): RuntimePermissionUiState =
      RuntimePermissionUiState(
          bluetooth = bluetoothState(context, activity, wasRequested),
          microphone =
              singlePermissionState(
                  context,
                  Manifest.permission.RECORD_AUDIO,
                  activity,
                  wasRequested,
              ),
          location = locationState(context, activity, wasRequested),
      )

  private fun bluetoothState(
      context: Context,
      activity: Activity?,
      wasRequested: Boolean,
  ): PermissionGrantState =
      if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
        PermissionGrantState.GRANTED
      } else {
        singlePermissionState(
            context,
            Manifest.permission.BLUETOOTH_CONNECT,
            activity,
            wasRequested,
        )
      }

  private fun locationState(
      context: Context,
      activity: Activity?,
      wasRequested: Boolean,
  ): PermissionGrantState {
    val fineGranted = isGranted(context, Manifest.permission.ACCESS_FINE_LOCATION)
    val coarseGranted = isGranted(context, Manifest.permission.ACCESS_COARSE_LOCATION)
    return when {
      fineGranted -> PermissionGrantState.GRANTED
      coarseGranted -> PermissionGrantState.APPROXIMATE
      activity != null && wasRequested &&
          isPermanentlyDenied(activity, Manifest.permission.ACCESS_FINE_LOCATION) &&
          isPermanentlyDenied(activity, Manifest.permission.ACCESS_COARSE_LOCATION) ->
          PermissionGrantState.PERMANENTLY_DENIED
      wasRequested -> PermissionGrantState.DENIED
      else -> PermissionGrantState.NOT_REQUESTED
    }
  }

  private fun singlePermissionState(
      context: Context,
      permission: String,
      activity: Activity?,
      wasRequested: Boolean,
  ): PermissionGrantState =
      when {
        isGranted(context, permission) -> PermissionGrantState.GRANTED
        activity != null && wasRequested && isPermanentlyDenied(activity, permission) ->
            PermissionGrantState.PERMANENTLY_DENIED
        wasRequested -> PermissionGrantState.DENIED
        else -> PermissionGrantState.NOT_REQUESTED
      }

  private fun isGranted(context: Context, permission: String): Boolean =
      ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

  private fun isPermanentlyDenied(activity: Activity, permission: String): Boolean =
      !ActivityCompat.shouldShowRequestPermissionRationale(activity, permission)
}
