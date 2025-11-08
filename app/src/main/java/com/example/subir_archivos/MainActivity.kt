package com.example.subir_archivos

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import android.widget.Button
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import android.content.Intent
import android.net.Uri
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import android.content.Context
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody

class MainActivity : AppCompatActivity() {

    private lateinit var btnSeleccionar: Button

    // CONFIGURA TUS DATOS DE SUPABASE AQUÍ:
    private val supabaseUrl = "https://cjbkbanguyuicnogtoys.supabase.co"
    private val supabaseKey = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJpc3MiOiJzdXBhYmFzZSIsInJlZiI6ImNqYmtiYW5ndXl1aWNub2d0b3lzIiwicm9sZSI6ImFub24iLCJpYXQiOjE3NjI1MjA2MjQsImV4cCI6MjA3ODA5NjYyNH0.swlXybU-WeCysDZgMgBuXFEP3X1qTd3UWXBffhme5DQ"
    private val bucketName = "archivos"

    private lateinit var storageManager: SupabaseStorageManager

    private val filePickerLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            result.data?.data?.let { uri ->
                subirArchivo(uri)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        // Inicializar el storage manager
        storageManager = SupabaseStorageManager(supabaseUrl, supabaseKey)

        btnSeleccionar = findViewById(R.id.btnSeleccionar)
        btnSeleccionar.setOnClickListener {
            seleccionarArchivo()
        }
    }

    private fun seleccionarArchivo() {
        val intent = Intent(Intent.ACTION_GET_CONTENT)
        intent.type = "*/*"
        intent.addCategory(Intent.CATEGORY_OPENABLE)
        filePickerLauncher.launch(intent)
    }

    private fun subirArchivo(fileUri: Uri) {
        val fileName = generarNombreArchivo(fileUri)

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val success = storageManager.uploadFile(
                    context = this@MainActivity,
                    fileUri = fileUri,
                    bucketName = bucketName,
                    fileName = fileName
                )

                launch(Dispatchers.Main) {
                    if (success) {
                        Toast.makeText(this@MainActivity, "✅ Archivo subido: $fileName", Toast.LENGTH_LONG).show()
                    } else {
                        Toast.makeText(this@MainActivity, "❌ Error en la subida", Toast.LENGTH_LONG).show()
                    }
                }
            } catch (e: Exception) {
                launch(Dispatchers.Main) {
                    Toast.makeText(this@MainActivity, "❌ Error: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun generarNombreArchivo(fileUri: Uri): String {
        // Obtener el nombre original del archivo
        var fileName = obtenerNombreOriginal(fileUri)

        // Si no tiene nombre original, generar uno con timestamp
        if (fileName == null) {
            // Detectar el tipo MIME para la extensión
            val mimeType = contentResolver.getType(fileUri)
            val extension = when (mimeType) {
                "image/jpeg" -> "jpg"
                "image/png" -> "png"
                "image/gif" -> "gif"
                "application/pdf" -> "pdf"
                "text/plain" -> "txt"
                "video/mp4" -> "mp4"
                else -> "bin" // extensión por defecto para tipos desconocidos
            }
            fileName = "archivo_${System.currentTimeMillis()}.$extension"
        }

        return fileName
    }

    private fun obtenerNombreOriginal(fileUri: Uri): String? {
        var result: String? = null
        if (fileUri.scheme == "content") {
            val cursor = contentResolver.query(fileUri, null, null, null, null)
            cursor?.use {
                if (it.moveToFirst()) {
                    // Intentar obtener el nombre de diferentes columnas
                    val displayNameIndex = it.getColumnIndex("_display_name")
                    if (displayNameIndex != -1) {
                        result = it.getString(displayNameIndex)
                    }
                }
            }
        }

        // Si no se pudo obtener el nombre, usar el último segmento de la URI
        if (result == null) {
            result = fileUri.lastPathSegment
        }

        return result
    }
}

// AGREGA ESTA CLASE AL FINAL DEL MISMO ARCHIVO
class SupabaseStorageManager(
    private val supabaseUrl: String,
    private val supabaseKey: String
) {
    private val client = OkHttpClient()

    suspend fun uploadFile(
        context: Context,
        fileUri: Uri,
        bucketName: String,
        fileName: String
    ): Boolean {
        return kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            try {
                val inputStream = context.contentResolver.openInputStream(fileUri)
                val fileBytes = inputStream?.readBytes() ?: return@withContext false

                val requestBody = fileBytes.toRequestBody("application/octet-stream".toMediaType())
                val request = Request.Builder()
                    .url("$supabaseUrl/storage/v1/object/$bucketName/$fileName")
                    .post(requestBody)
                    .header("Authorization", "Bearer $supabaseKey")
                    .header("apikey", supabaseKey)
                    .build()

                val response = client.newCall(request).execute()
                response.isSuccessful

            } catch (e: Exception) {
                e.printStackTrace()
                false
            }
        }
    }
}