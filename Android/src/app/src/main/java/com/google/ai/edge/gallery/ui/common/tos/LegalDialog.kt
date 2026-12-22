// SPDX-FileCopyrightText: 2026 DesignForFailure
// SPDX-License-Identifier: AGPL-3.0-or-later

package com.google.ai.edge.gallery.ui.common.tos

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.google.ai.edge.gallery.BuildConfig
import com.google.ai.edge.gallery.ui.common.ClickableLink
import com.google.android.gms.oss.licenses.OssLicensesMenuActivity

/** Reads a packaged legal text, or a short message when the asset is missing. */
fun readLegalAsset(context: Context, assetName: String): String =
  try {
    context.assets.open("${LegalDocuments.ASSET_DIR}/$assetName").bufferedReader().use {
      it.readText()
    }
  } catch (e: java.io.IOException) {
    "This text is missing from this build ($assetName). Get it from ${BuildConfig.SOURCE_REPOSITORY}."
  }

/**
 * "About and licenses": the copyright lines, the source offer, the license texts the APK carries and
 * the generated list of third-party libraries.
 */
@Composable
fun LegalDialog(onDismissed: () -> Unit) {
  val context = LocalContext.current
  var selected by remember { mutableStateOf<LegalDocument?>(null) }

  Dialog(onDismissRequest = { if (selected != null) selected = null else onDismissed() }) {
    Card(shape = RoundedCornerShape(28.dp)) {
      Column(modifier = Modifier.padding(24.dp)) {
        val doc = selected
        if (doc == null) {
          Text(
            "About and licenses",
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Medium),
          )
          Column(
            modifier =
              Modifier.verticalScroll(rememberScrollState()).weight(1f, fill = false).padding(top = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Text(
              "${BuildConfig.PRODUCT_NAME} is an unofficial fork of Google AI Edge Gallery. " +
                "It is not made, endorsed or supported by Google.",
              style = MaterialTheme.typography.bodyMedium,
            )
            Text(LegalDocuments.COPYRIGHT_NOTICE, style = MaterialTheme.typography.bodySmall)
            Text(
              "Version ${BuildConfig.VERSION_NAME}, build commit ${BuildConfig.BUILD_COMMIT}",
              style = MaterialTheme.typography.bodySmall,
            )
            ClickableLink(url = BuildConfig.SOURCE_REPOSITORY, linkText = "Source code")
            for (document in LegalDocuments.documents) {
              OutlinedButton(
                onClick = { selected = document },
                modifier = Modifier.fillMaxWidth(),
              ) {
                Text(document.title)
              }
            }
            OutlinedButton(
              onClick = {
                // Library names and license texts generated from the dependencies of this build.
                context.startActivity(Intent(context, OssLicensesMenuActivity::class.java))
              },
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text("Third-party libraries")
            }
          }
        } else {
          Text(doc.title, style = MaterialTheme.typography.titleMedium)
          // One list item per line: some texts (the LiteRT-LM notices) are very long.
          val lines = remember(doc) { readLegalAsset(context, doc.assetName).lines() }
          LazyColumn(modifier = Modifier.weight(1f, fill = false).padding(top = 12.dp)) {
            items(lines) { line ->
              Text(line.ifEmpty { " " }, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
            }
          }
        }
        Row(
          modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
          horizontalArrangement = Arrangement.End,
        ) {
          Button(onClick = { if (selected != null) selected = null else onDismissed() }) {
            Text(if (selected != null) "Back" else "Close")
          }
        }
      }
    }
  }
}
