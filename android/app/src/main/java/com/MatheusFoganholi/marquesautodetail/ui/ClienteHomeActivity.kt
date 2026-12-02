/**
 * Consulta o catálogo para o cliente e abre os detalhes da empresa selecionada. O fluxo sem conexão
 * identifica os dados locais de demonstração.
 */
package com.MatheusFoganholi.marquesautodetail.ui

import android.Manifest
import android.content.Intent
import android.os.Bundle
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.ConcatAdapter
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.MatheusFoganholi.marquesautodetail.R
import com.MatheusFoganholi.marquesautodetail.adapter.EmpresaAdapter
import com.MatheusFoganholi.marquesautodetail.adapter.CabecalhoEmpresasAdapter
import com.MatheusFoganholi.marquesautodetail.data.LocalMarketplaceRepository
import com.MatheusFoganholi.marquesautodetail.dto.EmpresaResponse
import com.MatheusFoganholi.marquesautodetail.dto.toModel
import com.MatheusFoganholi.marquesautodetail.network.RetrofitClient
import com.MatheusFoganholi.marquesautodetail.util.LocationHelper
import com.MatheusFoganholi.marquesautodetail.util.SessionManager
import com.MatheusFoganholi.marquesautodetail.util.ajustarBarrasDoSistema
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.chip.Chip
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

class ClienteHomeActivity : AppCompatActivity() {

    private lateinit var adapter: EmpresaAdapter
    private lateinit var txtLocalizacao: TextView
    private var consultaEmpresas: Call<List<EmpresaResponse>>? = null

    private val pedirPermissaoLocalizacao =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            carregarEmpresas()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_cliente_home)
        ajustarBarrasDoSistema()

        val lista = findViewById<RecyclerView>(R.id.recyclerEmpresasProximas)
        lista.layoutManager = LinearLayoutManager(this)
        val cabecalho = layoutInflater.inflate(R.layout.item_cabecalho_empresas, lista, false)
        val session = SessionManager(this)
        cabecalho.findViewById<TextView>(R.id.txtSaudacaoCliente).text = "Olá, ${session.nomeAtual()}"
        txtLocalizacao = cabecalho.findViewById(R.id.txtLocalizacaoCliente)

        adapter =
            EmpresaAdapter(emptyList()) { empresa ->
                val intent = Intent(this, EmpresaDetalheActivity::class.java)
                intent.putExtra(EmpresaDetalheActivity.EXTRA_EMPRESA_ID, empresa.id)
                startActivity(intent)
            }

        lista.apply {
            // Cabeçalho e cartões compartilham a mesma rolagem, sem cortar a lista ao atualizar.
            val config = ConcatAdapter.Config.Builder()
                .setStableIdMode(ConcatAdapter.Config.StableIdMode.ISOLATED_STABLE_IDS)
                .build()
            adapter = ConcatAdapter(config, CabecalhoEmpresasAdapter(cabecalho), this@ClienteHomeActivity.adapter)
        }

        cabecalho.findViewById<Chip>(R.id.chipUsarLocalizacao).setOnClickListener {
            pedirPermissaoLocalizacao.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                )
            )
        }

        findViewById<BottomNavigationView>(R.id.bottomCliente).setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_cliente_home -> true
                R.id.nav_cliente_historico -> {
                    startActivity(Intent(this, AgendamentosListaActivity::class.java))
                    true
                }
                R.id.nav_cliente_favoritos -> {
                    startActivity(Intent(this, FavoritosActivity::class.java))
                    true
                }
                R.id.nav_cliente_perfil -> {
                    startActivity(Intent(this, ClientePerfilActivity::class.java))
                    true
                }
                else -> false
            }
        }

        if (!LocationHelper.temPermissao(this)) {
            pedirPermissaoLocalizacao.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                )
            )
        } else {
            carregarEmpresas()
        }
    }

    override fun onResume() {
        super.onResume()
        carregarEmpresas()
    }

    private fun carregarEmpresas() {
        val localizacao = LocationHelper.ultimaLocalizacao(this)
        val lat = localizacao?.latitude ?: -23.5505
        val lng = localizacao?.longitude ?: -46.6333
        txtLocalizacao.text =
            if (localizacao != null) "Empresas próximas da sua localização"
            else "Empresas próximas de São Paulo"

        // Uma resposta anterior não pode substituir a consulta mais recente ao voltar à tela.
        consultaEmpresas?.cancel()
        val consulta = RetrofitClient.api(this).listarEmpresasProximas(lat, lng)
        consultaEmpresas = consulta
        consulta.enqueue(
                object : Callback<List<EmpresaResponse>> {
                    override fun onResponse(
                        call: Call<List<EmpresaResponse>>,
                        response: Response<List<EmpresaResponse>>,
                    ) {
                        if (call !== consultaEmpresas || isFinishing || isDestroyed) return
                        val empresas = response.body()
                        if (response.isSuccessful && empresas != null) {
                            adapter.atualizar(empresas.map { it.toModel() })
                        } else {
                            carregarFallbackLocal()
                        }
                    }

                    override fun onFailure(call: Call<List<EmpresaResponse>>, t: Throwable) {
                        if (call.isCanceled || call !== consultaEmpresas || isFinishing || isDestroyed) return
                        carregarFallbackLocal()
                    }
                }
            )
    }

    override fun onDestroy() {
        consultaEmpresas?.cancel()
        super.onDestroy()
    }

    private fun carregarFallbackLocal() {
        val localizacao = LocationHelper.ultimaLocalizacao(this)
        Toast.makeText(
                this,
                "API indisponível. Exibindo fallback local temporário.",
                Toast.LENGTH_SHORT,
            )
            .show()
        adapter.atualizar(LocalMarketplaceRepository.listarEmpresasProximas(localizacao))
    }
}
