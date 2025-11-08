import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody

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
    ): Boolean = withContext(Dispatchers.IO) {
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