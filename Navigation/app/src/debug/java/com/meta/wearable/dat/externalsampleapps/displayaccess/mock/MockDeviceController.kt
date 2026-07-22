/*
 * Copyright (c) Meta Platforms, Inc. and affiliates.
 * All rights reserved.
 *
 * This source code is licensed under the license found in the
 * LICENSE file in the root directory of this source tree.
 */

package com.meta.wearable.dat.externalsampleapps.displayaccess.mock

import android.content.Context
import com.meta.wearable.dat.mockdevice.MockDeviceKit
import com.meta.wearable.dat.mockdevice.api.GlassesModel
import com.meta.wearable.dat.mockdevice.api.MockDevice
import com.meta.wearable.dat.mockdevice.api.MockGlasses

/** Enables a ready-to-use simulated display device for local Debug builds. */
object MockDeviceController {
  @Volatile private var preparedInProcess = false

  fun enable(context: Context, onError: (String) -> Unit = {}) {
    if (preparedInProcess) return
    val kit = MockDeviceKit.getInstance(context.applicationContext)
    kit.enable()

    // Remove stale displayless mocks from an earlier debug run.
    kit.pairedDevices.toList().forEach(kit::unpairDevice)

    // META_GLASSES is the display-capable mock model; RAYBAN_META is displayless.
    kit.pairGlasses(GlassesModel.META_GLASSES).fold(
        onSuccess = {
          prepare(it)
          preparedInProcess = true
        },
        onFailure = { error, _ -> onError(error.description) },
    )
  }

  private fun prepare(device: MockDevice) {
    device.powerOn()
    (device as? MockGlasses)?.unfold()
    device.don()
  }
}
