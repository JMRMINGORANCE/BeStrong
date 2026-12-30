package com.bestrong.mobile.ui.profile

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext

/** Tipos de archivo de una copia de BeStrong (JSON o cifrada), como en Ajustes › Copia de seguridad. */
internal val BACKUP_MIME_TYPES = arrayOf("application/json", "application/octet-stream", "text/*")

/**
 * «Ya tengo copia de seguridad» en la bienvenida: abre el selector de archivos y sigue el mismo camino que restaurar
 * desde Ajustes (contraseña si va cifrada y resumen antes de confirmar). Al restaurar bien llama a [onRestored].
 * Devuelve la acción que lanza el selector.
 */
@Composable
fun rememberOnboardingRestore(vm: ProfileViewModel, onRestored: () -> Unit): () -> Unit {
    val context = LocalContext.current
    val done by rememberUpdatedState(onRestored)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let(vm::restoreBackup) }
    // En la bienvenida no hay barra de avisos: el resultado (o el error) sale como un aviso breve
    LaunchedEffect(vm) { vm.messages.collect { Toast.makeText(context, it, Toast.LENGTH_LONG).show() } }
    LaunchedEffect(vm) { vm.restored.collect { done() } }
    RestoreDialogs(vm)
    return { launcher.launch(BACKUP_MIME_TYPES) }
}
