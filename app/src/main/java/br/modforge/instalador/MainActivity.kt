package br.modforge.instalador

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.documentfile.provider.DocumentFile

class MainActivity : Activity() {
    private lateinit var status: TextView
    private lateinit var tutorial: TextView
    private val prefs by lazy { getSharedPreferences("config", MODE_PRIVATE) }
    private val site = "https://modforge-among-us.netlify.app/mods.html"
    private val dp by lazy { resources.displayMetrics.density }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val tela = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        tela.addView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = android.view.Gravity.BOTTOM
            setPadding((20 * dp).toInt(), (48 * dp).toInt(), (20 * dp).toInt(), (20 * dp).toInt())
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(Color.parseColor("#39347A"), Color.parseColor("#141233")))
            addView(texto("Instalador de mods", 30f, "#FFFFFF", true))
            addView(texto("Among Us", 30f, "#8FE3F0", true))
        })
        val corpo = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding((20 * dp).toInt(), (16 * dp).toInt(), (20 * dp).toInt(), (24 * dp).toInt()) }
                corpo.addView(texto("App não oficial. Não modifica o jogo.", 14f, "#8FE3F0", false))
        status = texto("", 15f, "#ECEAFF", false).apply { setPadding(0, (14 * dp).toInt(), 0, (6 * dp).toInt()) }
        corpo.addView(status)
        corpo.addView(botao("1. Escolher a pasta de mods", "#39347A") { startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT_TREE), 1) })
        corpo.addView(botao("2. Instalar uma DLL", "#FF5A6E") {
            startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply { addCategory(Intent.CATEGORY_OPENABLE); type = "*/*" }, 2)
        })
        corpo.addView(botao("Ver mods instalados", "#39347A") { listar() })
        corpo.addView(botao("Abrir meu site de mods", "#2A8FA0") { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(site))) })
        corpo.addView(botao("Como usar", "#39347A") { tutorial.visibility = if (tutorial.visibility == View.VISIBLE) View.GONE else View.VISIBLE })
        tutorial = texto(
            "1. Instale um carregador de mods para Android (como o Fusion Core) e abra o jogo uma vez por ele.\n\n" +
            "2. Toque em \"Escolher a pasta de mods\" e selecione a pasta de plugins do carregador.\n\n" +
            "3. No site, baixe a DLL do mod.\n\n" +
            "4. Toque em \"Instalar uma DLL\" e escolha o arquivo. Também dá para compartilhar a DLL com este app.\n\n" +
            "5. Abra o jogo pelo carregador.\n\n" +
            "Atenção: no Android 11 ou mais novo, a pasta Android/data pode estar bloqueada.\n\nArte do ícone: Vecteezy.",
            14f, "#ECEAFF", false
        ).apply { visibility = View.GONE; setPadding((16 * dp).toInt(), (16 * dp).toInt(), (16 * dp).toInt(), (16 * dp).toInt()); background = fundo("#1F1C4A") }
        corpo.addView(tutorial)
        tela.addView(corpo)
        setContentView(ScrollView(this).apply { setBackgroundColor(Color.parseColor("#141233")); addView(tela) })
        atualizar()
        if (intent?.action == Intent.ACTION_SEND) {
            @Suppress("DEPRECATION")
            (intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM))?.let { instalar(it) }
        }
    }

    private fun fundo(cor: String) = GradientDrawable().apply { setColor(Color.parseColor(cor)); cornerRadius = 16 * dp }

    private fun texto(t: String, tamanho: Float, cor: String, negrito: Boolean) = TextView(this).apply {
        text = t; textSize = tamanho; setTextColor(Color.parseColor(cor))
        if (negrito) setTypeface(typeface, android.graphics.Typeface.BOLD)
    }

    private fun botao(t: String, cor: String, acao: () -> Unit) = Button(this).apply {
        text = t; setTextColor(Color.WHITE); isAllCaps = false; textSize = 16f
        background = fundo(cor)
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, (54 * dp).toInt()).apply { topMargin = (10 * dp).toInt() }
        setOnClickListener { acao() }
    }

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
