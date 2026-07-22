/*
 * Copyright (c) Meta Platforms, Inc. and affiliates.
 * All rights reserved.
 *
 * This source code is licensed under the license found in the
 * LICENSE file in the root directory of this source tree.
 */

package com.meta.wearable.dat.externalsampleapps.displayaccess.network

import okhttp3.OkHttpClient

/** Creates HTTP clients without request, response, header, or body logging. */
object SecureHttpClientFactory {
  val sensitiveHeaders: Set<String> =
      setOf(
          "Authorization",
          "X-Goog-Api-Key",
      )

  fun create(): OkHttpClient = OkHttpClient.Builder().build()
}
