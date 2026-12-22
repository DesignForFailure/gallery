// SPDX-FileCopyrightText: 2026 DesignForFailure
// SPDX-License-Identifier: AGPL-3.0-or-later

package com.google.ai.edge.gallery

/** Which links the app accepts from the "deeplink" intent extra (set by notifications). */
object DeepLinkPolicy {
  /**
   * The app's own link scheme. It is derived from the application id (see branding.properties and
   * app/build.gradle.kts), so it is not the scheme of Google's published app and links meant for
   * that app never reach this one, nor the other way round.
   */
  val SCHEME: String = BuildConfig.DEEP_LINK_SCHEME

  /** A link to [path] inside this app, for example `linkTo("global_model_manager")`. */
  fun linkTo(path: String, scheme: String = SCHEME): String = "$scheme://$path"

  /**
   * Only the app's own deep links are followed. Web links are not opened on behalf of whoever sent
   * the intent: MainActivity is exported, so any app can set this extra.
   */
  fun isInternalLink(link: String, scheme: String = SCHEME): Boolean =
    link.startsWith("$scheme://")
}
