package com.lightbrowser.ui

import android.app.DownloadManager
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.lightbrowser.R

class DownloadsActivity : AppCompatActivity() {

    private lateinit var recyclerView: RecyclerView
    private lateinit var adapter: DownloadsAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_downloads)
        
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = "Descargas"

        recyclerView = findViewById(R.id.downloadsRecyclerView)
        recyclerView.layoutManager = LinearLayoutManager(this)
        adapter = DownloadsAdapter(this)
        recyclerView.adapter = adapter
        
        loadDownloads()
    }

    private fun loadDownloads() {
        val dm = getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val query = DownloadManager.Query().orderBy(DownloadManager.COLUMN_LAST_MODIFIED_TIMESTAMP, DownloadManager.Query.ORDER_DESCENDING)
        val cursor = dm.query(query)
        
        val downloads = mutableListOf<DownloadItem>()
        while (cursor.moveToNext()) {
            val id = cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_ID))
            val title = cursor.getString(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_TITLE))
            val description = cursor.getString(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_DESCRIPTION))
            val status = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
            val bytesDownloaded = cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
            val totalBytes = cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
            val localUri = cursor.getString(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_LOCAL_URI))
            val mimeType = cursor.getString(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_MEDIA_TYPE))
            
            downloads.add(DownloadItem(id, title ?: "Descarga", description ?: "", status, bytesDownloaded, totalBytes, localUri, mimeType))
        }
        cursor.close()
        adapter.submitList(downloads)
    }

    override fun onSupportNavigateUp(): Boolean {
        onBackPressed()
        return true
    }

    data class DownloadItem(
        val id: Long,
        val title: String,
        val description: String,
        val status: Int,
        val bytesDownloaded: Long,
        val totalBytes: Long,
        val localUri: String?,
        val mimeType: String?
    )

    class DownloadsAdapter(private val context: Context) : 
        androidx.recyclerview.widget.ListAdapter<DownloadItem, DownloadsAdapter.ViewHolder>(
            androidx.diffutil.DiffUtil.ItemCallback<DownloadItem> {
                override fun areItemsTheSame(oldItem: DownloadItem, newItem: DownloadItem) = oldItem.id == newItem.id
                override fun areContentsTheSame(oldItem: DownloadItem, newItem: DownloadItem) = oldItem == newItem
            }
        ) {

        class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
            val title: TextView = view.findViewById(R.id.downloadTitle)
            val status: TextView = view.findViewById(R.id.downloadStatus)
            val progress: TextView = view.findViewById(R.id.downloadProgress)
            val action: TextView = view.findViewById(R.id.downloadAction)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val view = LayoutInflater.from(parent.context).inflate(R.item.download_item, parent, false)
            return ViewHolder(view)
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val item = getItem(position)
            holder.title.text = item.title
            
            val statusText = when (item.status) {
                DownloadManager.STATUS_PENDING -> "Pendiente"
                DownloadManager.STATUS_RUNNING -> "Descargando..."
                DownloadManager.STATUS_PAUSED -> "Pausado"
                DownloadManager.STATUS_SUCCESSFUL -> "Completado"
                DownloadManager.STATUS_FAILED -> "Fallido"
                else -> "Desconocido"
            }
            holder.status.text = statusText
            
            if (item.totalBytes > 0) {
                val percent = (item.bytesDownloaded * 100 / item.totalBytes)
                holder.progress.text = "$percent% (${formatBytes(item.bytesDownloaded)}/${formatBytes(item.totalBytes)})"
            } else {
                holder.progress.text = formatBytes(item.bytesDownloaded)
            }
            
            holder.action.text = when (item.status) {
                DownloadManager.STATUS_RUNNING -> "Pausar"
                DownloadManager.STATUS_PAUSED -> "Reanudar"
                DownloadManager.STATUS_SUCCESSFUL -> "Abrir"
                else -> ""
            }
            
            holder.action.setOnClickListener {
                val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
                when (item.status) {
                    DownloadManager.STATUS_RUNNING -> dm.pauseDownload(item.id)
                    DownloadManager.STATUS_PAUSED -> dm.resumeDownload(item.id)
                    DownloadManager.STATUS_SUCCESSFUL -> openFile(item)
                }
                loadDownloads() // Refresh
            }
        }

        private fun openFile(item: DownloadItem) {
            item.localUri?.let { uri ->
                val intent = android.content.Intent(android.content.Intent.ACTION_VIEW)
                intent.setDataAndType(Uri.parse(uri), item.mimeType ?: "*/*")
                intent.addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                try {
                    context.startActivity(intent)
                } catch (e: Exception) {
                    android.widget.Toast.makeText(context, "No se puede abrir: ${e.message}", android.widget.Toast.LENGTH_SHORT).show()
                }
            }
        }

        private fun formatBytes(bytes: Long): String {
            return when {
                bytes < 1024 -> "$bytes B"
                bytes < 1024 * 1024 -> String.format("%.1f KB", bytes / 1024.0)
                bytes < 1024 * 1024 * 1024 -> String.format("%.1f MB", bytes / (1024.0 * 1024.0))
                else -> String.format("%.1f GB", bytes / (1024.0 * 1024.0 * 1024.0))
            }
        }
    }
}