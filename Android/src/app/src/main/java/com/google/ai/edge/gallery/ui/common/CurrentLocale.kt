// SPDX-FileCopyrightText: 2026 DesignForFailure
// SPDX-License-Identifier: AGPL-3.0-or-later

package com.google.ai.edge.gallery.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalConfiguration
import java.util.Locale

/**
 * The locale to format numbers and dates in. Read from the composition's configuration, so the
 * screen is recomposed when the language changes; `Locale.getDefault()` in a composable is not
 * observed (lint rule NonObservableLocale).
 */
@Composable
@ReadOnlyComposable
fun currentLocale(): Locale = LocalConfiguration.current.locales[0]
