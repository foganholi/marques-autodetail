/**
 * Valida os campos de cadastro, envia o perfil escolhido para a API e inicia a sessão somente após
 * uma resposta válida.
 */
package com.MatheusFoganholi.marquesautodetail.ui

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.RadioGroup
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.MatheusFoganholi.marquesautodetail.R
import com.MatheusFoganholi.marquesautodetail.dto.AuthResponse
import com.MatheusFoganholi.marquesautodetail.dto.RegisterRequest
import com.MatheusFoganholi.marquesautodetail.model.UserRole
import com.MatheusFoganholi.marquesautodetail.network.RetrofitClient
import com.MatheusFoganholi.marquesautodetail.util.SessionManager
import com.MatheusFoganholi.marquesautodetail.util.ajustarBarrasDoSistema
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response
import org.json.JSONObject

class CadastroActivity : AppCompatActivity() {

    private lateinit var edtNome: EditText
    private lateinit var edtEmail: EditText
    private lateinit var edtSenha: EditText
    private lateinit var edtConfirmarSenha: EditText
    private lateinit var btnCriarConta: Button
    private lateinit var btnVoltar: Button
    private lateinit var radioGroupTipoConta: RadioGroup
    private lateinit var edtCnpj: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_cadastro)
        ajustarBarrasDoSistema()

        edtNome = findViewById(R.id.edtNome)
        edtEmail = findViewById(R.id.edtEmailCadastro)
        edtSenha = findViewById(R.id.edtSenhaCadastro)
        edtConfirmarSenha = findViewById(R.id.edtConfirmarSenha)
        btnCriarConta = findViewById(R.id.btnCriarConta)
        btnVoltar = findViewById(R.id.btnVoltar)
        radioGroupTipoConta = findViewById(R.id.radioGroupTipoConta)
        edtCnpj = findViewById(R.id.edtCnpjCadastro)
        radioGroupTipoConta.setOnCheckedChangeListener { _, _ -> atualizarTipoConta() }
        if (intent.getStringExtra("perfil") == UserRole.EMPRESA.name) {
            radioGroupTipoConta.check(R.id.rbContaEmpresa)
        }
        atualizarTipoConta()

        btnVoltar.setOnClickListener { finish() }

        btnCriarConta.setOnClickListener {
            val nome = edtNome.text.toString().trim()
            val email = edtEmail.text.toString().trim()
            val senha = edtSenha.text.toString().trim()
            val confirmarSenha = edtConfirmarSenha.text.toString().trim()

            if (nome.isEmpty() || email.isEmpty() || senha.isEmpty() || confirmarSenha.isEmpty()) {
                Toast.makeText(this, "Preencha todos os campos", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            if (senha != confirmarSenha) {
                Toast.makeText(this, "As senhas não coincidem", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            cadastrarUsuario(nome, email, senha, roleSelecionada())
        }
    }

    private fun atualizarTipoConta() {
        val empresa = roleSelecionada() == UserRole.EMPRESA
        edtCnpj.visibility = if (empresa) View.VISIBLE else View.GONE
        edtNome.hint = if (empresa) "Nome da empresa" else "Seu nome"
        btnCriarConta.text = if (empresa) "Criar conta de empresa" else "Criar conta de cliente"
    }

    private fun roleSelecionada(): UserRole {
        return if (radioGroupTipoConta.checkedRadioButtonId == R.id.rbContaEmpresa) UserRole.EMPRESA
        else UserRole.CLIENTE
    }

    private fun cadastrarUsuario(nome: String, email: String, senha: String, role: UserRole) {
        val cnpj = edtCnpj.text.toString().filter { it in '0'..'9' }
        if (role == UserRole.EMPRESA && cnpj.length != 14) {
            edtCnpj.error = "Informe o CNPJ com 14 números"
            edtCnpj.requestFocus()
            return
        }
        val request =
            RegisterRequest(
                nome = nome,
                email = email,
                senha = senha,
                nomeFantasia = if (role == UserRole.EMPRESA) nome else null,
                cnpj = if (role == UserRole.EMPRESA) cnpj else null,
            )
        btnCriarConta.isEnabled = false
        radioGroupTipoConta.getChildAt(0).isEnabled = false
        radioGroupTipoConta.getChildAt(1).isEnabled = false
        val chamada =
            if (role == UserRole.EMPRESA) {
                RetrofitClient.api(this).cadastrarEmpresa(request)
            } else {
                RetrofitClient.api(this).cadastrarCliente(request)
            }

        chamada.enqueue(
            object : Callback<AuthResponse> {
                override fun onResponse(
                    call: Call<AuthResponse>,
                    response: Response<AuthResponse>,
                ) {
                    val auth = response.body()
                    liberarFormulario()
                    if (response.isSuccessful && auth != null) {
                        if (auth.role != role.name) {
                            Toast.makeText(this@CadastroActivity, "O perfil recebido não corresponde ao cadastro solicitado", Toast.LENGTH_LONG).show()
                            return
                        }
                        SessionManager(this@CadastroActivity).salvarAuth(auth)
                        Toast.makeText(
                                this@CadastroActivity,
                                "Conta criada com sucesso",
                                Toast.LENGTH_SHORT,
                            )
                            .show()
                        val destino =
                            if (UserRole.from(auth.role) == UserRole.EMPRESA)
                                EmpresaDashboardActivity::class.java
                            else ClienteHomeActivity::class.java
                        startActivity(Intent(this@CadastroActivity, destino))
                        finish()
                    } else {
                        Toast.makeText(
                                this@CadastroActivity,
                                runCatching { JSONObject(response.errorBody()?.string() ?: "{}").optString("erro").ifBlank { "Não foi possível cadastrar. Confira os dados." } }.getOrDefault("Não foi possível cadastrar"),
                                Toast.LENGTH_SHORT,
                            )
                            .show()
                    }
                }

                override fun onFailure(call: Call<AuthResponse>, t: Throwable) {
                    liberarFormulario()
                    Toast.makeText(
                            this@CadastroActivity,
                            "Não foi possível conectar. Verifique sua internet e tente novamente.",
                            Toast.LENGTH_LONG,
                        )
                        .show()
                }
            }
        )
    }

    private fun liberarFormulario() {
        btnCriarConta.isEnabled = true
        radioGroupTipoConta.getChildAt(0).isEnabled = true
        radioGroupTipoConta.getChildAt(1).isEnabled = true
    }
}
