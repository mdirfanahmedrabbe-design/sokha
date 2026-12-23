package com.irfan.sokha.ui

import android.content.pm.PackageManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.irfan.sokha.assistant.SokhaEngine
import com.irfan.sokha.permissions.AppPermissionStore

@Composable
fun AppPermissionsScreen(engine: SokhaEngine, lang: String, resumeTick: Int) {
    val context = LocalContext.current
    val store = remember { AppPermissionStore(context) }
    val pm = context.packageManager
    val apps = remember {
        pm.queryIntentActivities(android.content.Intent(android.content.Intent.ACTION_MAIN).addCategory(android.content.Intent.CATEGORY_LAUNCHER), 0)
            .map { ri ->
                val label = try { ri.loadLabel(pm).toString() } catch (e: Exception) { ri.activityInfo.packageName }
                val pkg = ri.activityInfo.packageName
                Triple(label, pkg, store.isAllowed(pkg))
            }
            .distinctBy { it.second }
            .sortedBy { it.first.lowercase() }
    }
    val allowedState = remember { androidx.compose.runtime.mutableStateOf(store.allowed()) }
    val allowed = allowedState.value

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text(if (lang == "en") "App permissions" else "অ্যাপ অনুমতি", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        Text(
            if (lang == "en") "Sokha can open and touch only allowed apps. Default is off."
            else "সখা শুধু অনুমতি দেওয়া অ্যাপ খুলতে ও ছোঁতে পারবে। ডিফল্ট বন্ধ।",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(vertical = 8.dp),
        )
        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(apps) { (label, pkg, _) ->
                Card(Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(label, fontSize = 14.sp)
                            Text(pkg, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = allowedState.value.contains(pkg),
                            onCheckedChange = { v ->
                                store.setAllowed(pkg, v)
                                allowedState.value = store.allowed()
                            },
                        )
                    }
                }
            }
        }
    }
}