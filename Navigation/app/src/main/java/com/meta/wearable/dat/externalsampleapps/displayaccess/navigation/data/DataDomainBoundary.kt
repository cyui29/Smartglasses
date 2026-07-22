/*
 * Copyright (c) Meta Platforms, Inc. and affiliates.
 * All rights reserved.
 *
 * This source code is licensed under the license found in the
 * LICENSE file in the root directory of this source tree.
 */

package com.meta.wearable.dat.externalsampleapps.displayaccess.navigation.data

import com.meta.wearable.dat.externalsampleapps.displayaccess.navigation.domain.Destination
import com.meta.wearable.dat.externalsampleapps.displayaccess.navigation.domain.PlaceIntent

/**
 * Network DTOs stay inside data packages. Each API implementation maps its response to a domain
 * value before it reaches a ViewModel or Compose UI.
 */
interface PlaceIntentMapper<in Dto> {
  fun toDomain(dto: Dto): PlaceIntent
}

interface DestinationMapper<in Dto> {
  fun toDomain(dto: Dto): Destination
}
