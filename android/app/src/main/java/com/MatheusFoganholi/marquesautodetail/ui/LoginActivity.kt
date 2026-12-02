/**
 * Envia e-mail e senha para a API, armazena a sessão retornada e direciona o usuário para a tela do
 * perfil correspondente.
 */
package com.MatheusFoganholi.marquesautodetail.ui

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.RadioGroup
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.MatheusFoganholi.marquesautodetail.R
import com.MatheusFoganholi.marquesautodetail.dto.AuthResponse
import com.MatheusFoganholi.marquesautodetail.dto.LoginRequest
import com.MatheusFoganholi.marquesautodetail.model.UserRole
import com.MatheusFoganholi.marquesautodetail.network.RetrofitClient
import com.MatheusFoganholi.marquesautodetail.util.SessionManager
import com.MatheusFoganholi.marquesautodetail.util.ajustarBarrasDoSistema
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response
import org.json.JSONObject

class LoginActivity : AppCompatActivity() {

    private lateinit var edtEmail: EditText
    private lateinit var edtSenha: EditText
    private lateinit var btnEntrar: Button
    private lateinit var btnCadastrar: Button
    private lateinit var btnVoltar: Button
    private lateinit var radioGroupRole: RadioGroup

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_login)
        ajustarBarrasDoSistema()

        edtEmail = findViewById(R.id.edtEmail)
        edtSenha = findViewById(R.id.edtSenha)
        btnEntrar = findViewById(R.id.btnEntrar)
        btnCadastrar = findViewById(R.id.btnCadastrar)
        btnVoltar = findViewById(R.id.btnVoltar)
        radioGroupRole = findViewById(R.id.radioGroupLoginRole)

        btnVoltar.setOnClickListener { finish() }

        btnEntrar.setOnClickListener {
            val email = edtEmail.text.toString().trim()
            val senha = edtSenha.text.toString().trim()

            if (email.isEmpty() || senha.isEmpty()) {
                Toast.makeText(this, "Preencha todos os campos", Toast.LENGTH_SHORT).show()
            } else {
                fazerLogin(email, senha)
            }
        }

        btnCadastrar.setOnClickListener {
            startActivity(Intent(this, CadastroActivity::class.java).putExtra("perfil", roleSelecionada().name))
        }
    }

    private fun abrirFluxoPorRole(role: UserRole) {
        val destino =
            if (role == UserRole.EMPRESA) EmpresaDashboardActivity::class.java
            else ClienteHomeActivity::class.java
        startActivity(Intent(this, destino))
        finish()
    }

    private fun roleSelecionada(): UserRole =
        if (radioGroupRole.checkedRadioButtonId == R.id.rbLoginEmpresa) UserRole.EMPRESA else UserRole.CLIENTE

    private fun fazerLogin(email: String, senha: String) {
        val role = roleSelecionada()
        btnEntrar.isEnabled = false
        radioGroupRole.getChildAt(0).isEnabled = false
        radioGroupRole.getChildAt(1).isEnabled = false
        RetrofitClient.api(this)
            .login(LoginRequest(email, senha, role.name))
            .enqueue(
                object : Callback<AuthResponse> {
                    override fun onResponse(
                        call: Call<AuthResponse>,
                        response: Response<AuthResponse>,
                    ) {
                        val auth = response.body()
                        liberarFormulario()
                        if (response.isSuccessful && auth != null) {
                            // Uma sessão só é salva se o perfil da resposta corresponde à seleção.
                            if (auth.role != role.name) {
                                Toast.makeText(this@LoginActivity, "Selecione o tipo correto da sua conta", Toast.LENGTH_LONG).show()
                                return
                            }
                            SessionManager(this@LoginActivity).salvarAuth(auth)
                            Toast.makeText(
                                    this@LoginActivity,
                                    "Login realizado com sucesso",
                                    Toast.LENGTH_SHORT,
                                )
                                .show()
                            abrirFluxoPorRole(UserRole.from(auth.role))
                        } else {
                            Toast.makeText(
                                    this@LoginActivity,
                                    runCatching { JSONObject(response.errorBody()?.string() ?: "{}").optString("erro").ifBlank { "E-mail ou senha inválidos" } }.getOrDefault("Não foi possível entrar"),
                                    Toast.LENGTH_SHORT,
                                )
                                .show()
                        }
                    }

                    override fun onFailure(call: Call<AuthResponse>, t: Throwable) {
                        liberarFormulario()
                        Toast.makeText(
                                this@LoginActivity,
                                "Não foi possível conectar. Verifique sua internet e tente novamente.",
                                Toast.LENGTH_LONG,
                            )
                            .show()
                    }
                }
            )
    }

    private fun liberarFormulario() {
        btnEntrar.isEnabled = true
        radioGroupRole.getChildAt(0).isEnabled = true
        radioGroupRole.getChildAt(1).isEnabled = true
    }
}
