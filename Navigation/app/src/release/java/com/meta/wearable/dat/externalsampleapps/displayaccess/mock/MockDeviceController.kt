/*
 * Copyright (c) Meta Platforms, Inc. and affiliates.
 * All rights reserved.
 *
 * This source code is licensed under the license found in the
 * LICENSE file in the root directory of this source tree.
 */

package com.meta.wearable.dat.externalsampleapps.displayaccess.mock

import android.content.Context

/** No-op in release builds; Debug builds use the MockDeviceKit implementation. */
object MockDeviceController {
  fun enable(context: Context, onError: (String) -> Unit = {}) = Unit
}
