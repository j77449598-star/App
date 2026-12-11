package br.modforge.instalador

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.documentfile.provider.DocumentFile

class MainActivity : Activity() {
    private lateinit var status: TextView
    private val prefs by lazy { getSharedPreferences("config", MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val layout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(48, 96, 48, 48) }
        status = TextView(this).apply { textSize = 16f }
        layout.addView(TextView(this).apply { text = "Instalador de Mods (não oficial)"; textSize = 22f })
        layout.addView(button("1. Escolher a pasta de mods") { startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT_TREE), 1) })
        layout.addView(button("2. Escolher a DLL e instalar") {
            startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply { addCategory(Intent.CATEGORY_OPENABLE); type = "*/*" }, 2)
        })
        layout.addView(button("Ver mods instalados") { listar() })
        layout.addView(status)
        setContentView(layout)
        atualizar()
        if (intent?.action == Intent.ACTION_SEND) {
            @Suppress("DEPRECATION")
            (intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM))?.let { instalar(it) }
        }
    }

    private fun button(texto: String, acao: () -> Unit) = Button(this).apply { text = texto; setOnClickListener { acao() } }

    private fun pasta(): DocumentFile? = prefs.getString("pasta", null)?.let { DocumentFile.fromTreeUri(this, Uri.parse(it)) }

    private fun atualizar() { status.text = if (pasta() == null) "Escolha primeiro a pasta de plugins do seu carregador de mods." else "Pasta: ${pasta()?.name}" }

    private fun listar() {
        val nomes = pasta()?.listFiles()?.mapNotNull { it.name }?.filter { it.endsWith(".dll") }
        status.text = if (nomes.isNullOrEmpty()) "Nenhum mod nessa pasta." else nomes.joinToString("\n")
    }

    private fun instalar(uri: Uri) {
        val destino = pasta() ?: return run { status.text = "Escolha a pasta primeiro." }
        val nome = (DocumentFile.fromSingleUri(this, uri)?.name ?: "mod.dll").replace(Regex("[^A-Za-z0-9_.\\-]"), "_")
        if (!nome.endsWith(".dll", ignoreCase = true)) return run { status.text = "Só arquivos .dll." }
        try {
            destino.findFile(nome)?.delete()
            val novo = destino.createFile("application/octet-stream", nome.removeSuffix(".dll"))
                ?: return run { status.text = "Não foi possível criar o arquivo." }
            contentResolver.openInputStream(uri)!!.use { entrada -> contentResolver.openOutputStream(novo.uri)!!.use { entrada.copyTo(it) } }
            status.text = "Instalado: ${novo.name}. Abra o jogo pelo carregador."
        } catch (e: Exception) { status.text = "Erro: ${e.message}" }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        val uri = data?.data
        if (resultCode != RESULT_OK || uri == null) return
        if (requestCode == 1) {
            contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            prefs.edit().putString("pasta", uri.toString()).apply()
            atualizar()
        } else instalar(uri)
    }
}
