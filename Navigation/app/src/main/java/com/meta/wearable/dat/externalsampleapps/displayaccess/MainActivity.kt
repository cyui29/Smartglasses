/*
 * Copyright (c) Meta Platforms, Inc. and affiliates.
 * All rights reserved.
 *
 * This source code is licensed under the license found in the
 * LICENSE file in the root directory of this source tree.
 */

package com.meta.wearable.dat.externalsampleapps.displayaccess

import android.Manifest.permission.BLUETOOTH
import android.Manifest.permission.BLUETOOTH_CONNECT
import android.Manifest.permission.ACCESS_COARSE_LOCATION
import android.Manifest.permission.ACCESS_FINE_LOCATION
import android.Manifest.permission.RECORD_AUDIO
import android.os.Bundle
import android.os.Build
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions
import androidx.activity.viewModels
import com.meta.wearable.dat.core.Wearables
import com.meta.wearable.dat.externalsampleapps.displayaccess.config.AppConfiguration
import com.meta.wearable.dat.externalsampleapps.displayaccess.permissions.RuntimePermissionReader
import com.meta.wearable.dat.externalsampleapps.displayaccess.mock.MockDeviceController
import com.meta.wearable.dat.externalsampleapps.displayaccess.ui.AppScaffold
import com.meta.wearable.dat.externalsampleapps.displayaccess.ui.DisplayAccessTheme
import com.meta.wearable.dat.externalsampleapps.displayaccess.wearables.WearablesViewModel

class MainActivity : ComponentActivity() {
  companion object {
    @Volatile private var datInitializedInProcess = false
  }

  private val permissions =
      buildList {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) add(BLUETOOTH_CONNECT)
        add(RECORD_AUDIO)
        add(ACCESS_COARSE_LOCATION)
        add(ACCESS_FINE_LOCATION)
      }
  private val wearablesViewModel: WearablesViewModel by viewModels()
  private var permissionRequestInFlight = false
  private var permissionRequestCompleted = false
  private val permissionsLauncher =
      registerForActivityResult(RequestMultiplePermissions()) { results ->
        permissionRequestInFlight = false
        permissionRequestCompleted = true
        updatePermissionState()
        initializeDatIfReady()
        if (!RuntimePermissionReader.read(this, this, true).canInitializeDat) {
          Toast.makeText(this, "Bluetooth, microphone, and location permissions are required", Toast.LENGTH_LONG).show()
        }
      }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent { DisplayAccessTheme { AppScaffold(wearablesViewModel = wearablesViewModel) } }
    AppConfiguration.fromBuildConfig().validationError?.let { error ->
      Toast.makeText(this, error.userMessage, Toast.LENGTH_LONG).show()
    }
  }

  override fun onStart() {
    super.onStart()
    updatePermissionState()
    val permissionState = RuntimePermissionReader.read(this, this, permissionRequestCompleted)
    if (permissionState.canInitializeDat) {
      initializeDatIfReady()
    } else if (!permissionRequestCompleted && !permissionRequestInFlight) {
      requestRuntimePermissions()
    }
  }

  fun requestRuntimePermissions() {
    permissionRequestCompleted = true
    requestRuntimePermissionsInternal()
  }

  private fun requestRuntimePermissionsInternal() {
    if (permissionRequestInFlight) return
    permissionRequestInFlight = true
    permissionsLauncher.launch(permissions.toTypedArray())
  }

  private fun updatePermissionState() {
    wearablesViewModel.updatePermissionState(
        RuntimePermissionReader.read(this, this, permissionRequestCompleted),
    )
  }

  private fun initializeDatIfReady() {
    val permissionState = RuntimePermissionReader.read(this, this, permissionRequestCompleted)
    if (!permissionState.canInitializeDat) return
    if (datInitializedInProcess) {
      wearablesViewModel.markDatInitialized()
      wearablesViewModel.startObserving()
      return
    }

    Wearables.initialize(this).fold(
        onSuccess = {
          datInitializedInProcess = true
          MockDeviceController.enable(this) { message ->
            Toast.makeText(this, "MockDeviceKit: $message", Toast.LENGTH_LONG).show()
          }
          wearablesViewModel.markDatInitialized()
          wearablesViewModel.startObserving()
        },
        onFailure = { error, _ ->
          wearablesViewModel.reportInitializationError(error.description)
          Toast.makeText(this, error.description, Toast.LENGTH_LONG).show()
        },
    )
  }
}
