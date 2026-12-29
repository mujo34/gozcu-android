package com.gozcu.alarm

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.gozcu.alarm.databinding.ActivityHistoryBinding
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class HistoryActivity : AppCompatActivity() {

    private lateinit var binding: ActivityHistoryBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityHistoryBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val dir = File(getExternalFilesDir(null), "gozcu_records")
        val files = dir.listFiles()?.sortedByDescending { it.lastModified() } ?: emptyList()

        binding.rvHistory.layoutManager = LinearLayoutManager(this)
        binding.rvHistory.adapter = object : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
            override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
                val tv = LayoutInflater.from(parent.context)
                    .inflate(android.R.layout.simple_list_item_2, parent, false)
                return object : RecyclerView.ViewHolder(tv) {}
            }

            override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
                val file = files[position]
                val fmt = SimpleDateFormat("dd.MM.yyyy HH:mm:ss", Locale.getDefault())
                val t1 = holder.itemView.findViewById<TextView>(android.R.id.text1)
                val t2 = holder.itemView.findViewById<TextView>(android.R.id.text2)
                t1.text = "${file.name} (${fmt.format(Date(file.lastModified()))})"
                t2.text = "Boyut: ${file.length() / 1024} KB"
                holder.itemView.setOnClickListener {
                    val uri = FileProvider.getUriForFile(
                        this@HistoryActivity,
                        "${packageName}.provider",
                        file
                    )
                    val intent = Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(uri, if (file.extension == "mp4") "video/mp4" else "image/jpeg")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    runCatching { startActivity(intent) }
                }
            }

            override fun getItemCount(): Int = files.size
        }
    }
}
