/**
 * Consulta os dados do cliente autenticado, confere a sessão e realiza logout. Respostas atrasadas
 * não devem restaurar uma sessão encerrada.
 */
package com.MatheusFoganholi.marquesautodetail.ui

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.MatheusFoganholi.marquesautodetail.R
import com.MatheusFoganholi.marquesautodetail.dto.AuthResponse
import com.MatheusFoganholi.marquesautodetail.network.RetrofitClient
import com.MatheusFoganholi.marquesautodetail.util.SessionManager
import com.MatheusFoganholi.marquesautodetail.util.ajustarBarrasDoSistema
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

class ClientePerfilActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val session = SessionManager(this)
        val token = session.tokenAtual()
        if (token.isNullOrBlank()) {
            voltarLogin()
            return
        }
        setContentView(R.layout.activity_cliente_perfil)
        ajustarBarrasDoSistema()

        findViewById<TextView>(R.id.txtPerfilClienteNome).text = session.nomeAtual()
        findViewById<TextView>(R.id.txtPerfilClienteEmail).text = session.emailAtual()
        findViewById<TextView>(R.id.txtPerfilClienteRole).text = "Conta: Cliente"

        findViewById<TextView>(R.id.btnVoltarPerfilCliente).setOnClickListener { finish() }
        findViewById<Button>(R.id.btnPerfilHistorico).setOnClickListener {
            startActivity(Intent(this, AgendamentosListaActivity::class.java))
        }
        findViewById<Button>(R.id.btnPerfilFavoritos).setOnClickListener {
            startActivity(Intent(this, FavoritosActivity::class.java))
        }
        findViewById<Button>(R.id.btnPerfilSair).setOnClickListener {
            session.limpar()
            startActivity(Intent(this, LoginActivity::class.java))
            finishAffinity()
        }
        RetrofitClient.api(this)
            .minhaConta()
            .enqueue(
                object : Callback<AuthResponse> {
                    override fun onResponse(
                        call: Call<AuthResponse>,
                        response: Response<AuthResponse>,
                    ) {
                        if (isFinishing || isDestroyed || session.tokenAtual() != token) return
                        if (response.code() == 401 || response.code() == 403) {
                            session.limpar()
                            voltarLogin()
                            return
                        }
                        val auth = response.body()
                        if (response.isSuccessful && auth != null) {
                            // /auth/me devolve token vazio: conservar o token de login.
                            session.salvarAuth(auth.copy(token = token))
                            findViewById<TextView>(R.id.txtPerfilClienteNome).text = auth.nome
                            findViewById<TextView>(R.id.txtPerfilClienteEmail).text = auth.email
                            findViewById<TextView>(R.id.txtPerfilClienteRole).text =
                                "Conta: Cliente - sessão validada"
                        } else {
                            findViewById<TextView>(R.id.txtPerfilClienteRole).text =
                                "Conta: Cliente - dados locais não atualizados"
                        }
                    }

                    override fun onFailure(call: Call<AuthResponse>, t: Throwable) {
                        if (isFinishing || isDestroyed || session.tokenAtual() != token) return
                        findViewById<TextView>(R.id.txtPerfilClienteRole).text =
                            "Conta: Cliente - dados locais (sem conexão)"
                    }
                }
            )
    }

    private fun voltarLogin() {
        startActivity(
            Intent(this, LoginActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        )
        finish()
    }
}
