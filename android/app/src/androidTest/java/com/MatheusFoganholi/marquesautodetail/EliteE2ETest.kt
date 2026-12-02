/**
 * Jornadas ponta a ponta com Espresso no emulador, API real e PostgreSQL de teste. O controle local
 * prepara fixtures e injeta falhas identificadas; as asserções conferem a interface e os efeitos
 * persistidos.
 */
package com.MatheusFoganholi.marquesautodetail

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.view.View
import android.widget.DatePicker
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.*
import androidx.test.espresso.UiController
import androidx.test.espresso.ViewAction
import androidx.test.espresso.action.ViewActions.*
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.*
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import com.MatheusFoganholi.marquesautodetail.ui.*
import com.MatheusFoganholi.marquesautodetail.util.SessionManager
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import org.hamcrest.Matcher
import org.hamcrest.Matchers.*
import org.json.JSONObject
import org.junit.*
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class EliteE2ETest {
    private val inst = InstrumentationRegistry.getInstrumentation()
    private lateinit var fixture: JSONObject
    private var scenario: ActivityScenario<LoginActivity>? = null
    @get:Rule val name = org.junit.rules.TestName()

    private fun control(path: String): JSONObject {
        val c = URL("http://10.0.2.2:18082/$path").openConnection() as HttpURLConnection
        c.connectTimeout = 15000
        c.readTimeout = 30000
        check(c.responseCode == 200) { "Fixture HTTP ${c.responseCode} $path" }
        return JSONObject(c.inputStream.bufferedReader().use { it.readText() })
    }

    private fun waitEvent(path: String, status: Int, method: String = "POST") {
        val end = System.currentTimeMillis() + 15000
        while (System.currentTimeMillis() < end) {
            val e = control("events").getJSONArray("eventos")
            for (i in 0 until e.length()) {
                val x = e.getJSONObject(i)
                val observed = x.getString("caminho")
                if (
                    (observed == path || (path.endsWith("/") && observed.startsWith(path))) &&
                        x.getInt("status") == status &&
                        x.getString("metodo") == method
                ) {
                    inst.waitForIdleSync()
                    Thread.sleep(300)
                    return
                }
            }
            Thread.sleep(200)
        }
        throw AssertionError("Resposta real do proxy não observada $method $path status=$status")
    }

    private fun waitFor(id: Int, text: String? = null, timeout: Long = 15000) {
        val until = System.currentTimeMillis() + timeout
        var last: Throwable? = null
        while (System.currentTimeMillis() < until) {
            try {
                onView(withId(id))
                    .check(
                        matches(
                            if (text == null) isAssignableFrom(View::class.java)
                            else withText(containsString(text))
                        )
                    )
                return
            } catch (t: Throwable) {
                last = t
                Thread.sleep(250)
            }
        }
        throw AssertionError("Tela/campo esperado id=$id texto=$text", last)
    }

    private fun waitAbsent(matcher: Matcher<View>, timeout: Long = 15000) {
        val until = System.currentTimeMillis() + timeout
        var last: Throwable? = null
        while (System.currentTimeMillis() < until) {
            try {
                onView(matcher)
                    .check(androidx.test.espresso.assertion.ViewAssertions.doesNotExist())
                return
            } catch (t: Throwable) {
                last = t
                Thread.sleep(150)
            }
        }
        throw AssertionError("View deveria ter sido removida após resposta assíncrona", last)
    }

    private fun clickId(id: Int) {
        val until = System.currentTimeMillis() + 15000
        var previous = ""
        var stable = 0
        while (true) {
            try {
                onView(withId(id)).check(matches(allOf(isDisplayed(), isEnabled())))
                var position = ""
                onView(withId(id)).check { v, missing ->
                    if (missing != null) throw missing
                    val view = v ?: throw AssertionError("Controle ausente")
                    // Ao voltar de outra tela, aguarda a janela aceitar o próximo toque.
                    Assert.assertTrue("Aguardar a janela ativa antes de clicar", view.hasWindowFocus())
                    val rect = android.graphics.Rect()
                    Assert.assertTrue(view.getGlobalVisibleRect(rect))
                    Assert.assertFalse(
                        "Aguardar o teclado fechar antes de clicar",
                        view.rootWindowInsets?.isVisible(android.view.WindowInsets.Type.ime()) ==
                            true,
                    )
                    position = rect.toString()
                }
                stable = if (position == previous) stable + 1 else 0
                previous = position
                if (stable >= 2) break
            } catch (t: Throwable) {
                stable = 0
                if (System.currentTimeMillis() > until) throw t
            }
            if (System.currentTimeMillis() > until)
                throw AssertionError("Posição do controle não estabilizou antes do clique")
            Thread.sleep(100)
        }
        onView(withId(id)).perform(click())
    }

    private fun clickScroll(id: Int) {
        waitFor(id)
        onView(withId(id)).perform(scrollTo())
        clickId(id)
    }

    private fun text(id: Int, value: String) {
        try {
            onView(withId(id)).check(matches(isDisplayed()))
        } catch (_: Throwable) {
            onView(withId(id)).perform(scrollTo())
        }
        onView(withId(id))
            .perform(
                replaceText(value),
                androidx.test.espresso.action.ViewActions.closeSoftKeyboard(),
            )
    }

    private fun shot(label: String) {
        val file = "${name.methodName}_$label.png"
        require(file.matches(Regex("[A-Za-z0-9_]+\\.png")))
        fun shell(command: String) {
            val fd = inst.uiAutomation.executeShellCommand(command)
            android.os.ParcelFileDescriptor.AutoCloseInputStream(fd).use { it.readBytes() }
        }
        shell("mkdir -p /sdcard/elite_e2e_evidencias")
        shell("screencap -p /sdcard/elite_e2e_evidencias/$file")
    }

    private fun launchLogin(clearAuth: Boolean = true) {
        if (clearAuth) inst.runOnMainSync { SessionManager(inst.targetContext).limpar() }
        scenario =
            ActivityScenario.launch(
                Intent(inst.targetContext, LoginActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            )
    }

    private fun login(role: String = "a") {
        val email = if (role == "empresa") "empresa@marques.com" else "cliente.$role@example.test"
        clickId(if (role == "empresa") R.id.rbLoginEmpresa else R.id.rbLoginCliente)
        text(R.id.edtEmail, email)
        text(R.id.edtSenha, if (role == "empresa") "123456" else "senha-e2e-123")
        clickId(R.id.btnEntrar)
        waitFor(if (role == "empresa") R.id.btnEmpresaAgendamentos else R.id.txtSaudacaoCliente)
    }

    private fun openBooking() {
        waitFor(R.id.txtSaudacaoCliente)
        val until = System.currentTimeMillis() + 15000
        while (true) {
            try {
                onView(withText("Elite AutoDetail E2E")).perform(click())
                break
            } catch (t: Throwable) {
                if (System.currentTimeMillis() > until) throw t
                Thread.sleep(250)
            }
        }
        waitFor(R.id.txtDetalheNomeEmpresa, "Elite AutoDetail E2E")
        waitFor(R.id.txtPrecoServico, "80,00")
        waitFor(R.id.txtDuracaoServico, "60 min")
        onView(withText("Lavagem E2E")).check(matches(isDisplayed()))
        onView(withId(R.id.btnAgendarServico)).perform(click())
        waitFor(R.id.btnEscolherData)
    }

    private fun date(value: String) {
        clickScroll(R.id.btnEscolherData)
        val parts = value.split('-').map { it.toInt() }
        onView(isAssignableFrom(DatePicker::class.java))
            .perform(
                object : ViewAction {
                    override fun getDescription() = "Selecionar data pelo DatePicker real"

                    override fun getConstraints(): Matcher<View> =
                        isAssignableFrom(DatePicker::class.java)

                    override fun perform(u: UiController, v: View) {
                        (v as DatePicker).updateDate(parts[0], parts[1] - 1, parts[2])
                        u.loopMainThreadUntilIdle()
                    }
                }
            )
        onView(withId(android.R.id.button1)).perform(click())
    }

    private fun selectSlot() {
        date(fixture.getString("date"))
        waitFor(R.id.txtAjudaHorarios, "Toque em um horário")
        onView(withText("09:00")).perform(scrollTo(), click())
        clickScroll(R.id.cbConfirmacao)
    }

    private fun confirm() {
        clickScroll(R.id.btnConfirmarAgendamento)
    }

    private fun history() {
        val until = System.currentTimeMillis() + 15000
        while (true) {
            try {
                onView(withId(R.id.txtSaudacaoCliente)).check(matches(isDisplayed()))
                val resumed = mutableListOf<Activity>()
                inst.runOnMainSync {
                    resumed.addAll(
                        ActivityLifecycleMonitorRegistry.getInstance()
                            .getActivitiesInStage(Stage.RESUMED)
                    )
                }
                if (resumed.any { it is ClienteHomeActivity }) break
            } catch (_: Throwable) {}
            if (System.currentTimeMillis() > until)
                throw AssertionError(
                    "Tela inicial precisa estar visível e retomada antes de abrir o histórico"
                )
            Thread.sleep(100)
        }
        inst.waitForIdleSync()
        clickId(R.id.nav_cliente_historico)
        waitFor(R.id.txtTituloListaAgendamentos, "Meu histórico")
    }

    private fun fault(path: String, status: Int = 500, method: String = "GET") {
        control(
            "fault?path=" +
                java.net.URLEncoder.encode(path, "UTF-8") +
                "&status=$status&method=$method"
        )
    }

    private fun logout() {
        clickId(R.id.nav_cliente_perfil)
        waitFor(R.id.btnPerfilSair)
        clickScroll(R.id.btnPerfilSair)
        waitFor(R.id.edtEmail)
    }

    @Before
    fun before() {
        inst.uiAutomation.grantRuntimePermission(
            inst.targetContext.packageName,
            android.Manifest.permission.ACCESS_FINE_LOCATION,
        )
        inst.uiAutomation.grantRuntimePermission(
            inst.targetContext.packageName,
            android.Manifest.permission.ACCESS_COARSE_LOCATION,
        )
        inst.targetContext
            .getSharedPreferences("marques_agendamentos", android.content.Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
        fixture = control("reset")
        launchLogin()
    }

    @After
    fun after() {
        try {
            shot("final")
        } catch (_: Throwable) {}
        control("online")
        scenario?.close()
    }

    @Test
    fun CT008_logout_impede_reabrir_historico_privado() {
        login()
        logout()
        Assert.assertNull(
            "Logout precisa remover o token real antes de qualquer preparação do teste",
            SessionManager(inst.targetContext).tokenAtual(),
        )
        androidx.test.espresso.Espresso.pressBackUnconditionally()
        launchLogin(false)
        inst.runOnMainSync {
            inst.targetContext.startActivity(
                Intent(inst.targetContext, AgendamentosListaActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
        waitFor(R.id.edtEmail)
        Assert.assertNull(SessionManager(inst.targetContext).tokenAtual())
    }

    @Test
    fun EXE013_historico_reabre_apos_voltar_para_inicio() {
        control("seed-pendente")
        login()
        history()
        waitFor(R.id.txtStatusAgendamento, "PENDENTE")
        androidx.test.espresso.Espresso.pressBack()
        waitFor(R.id.txtSaudacaoCliente)
        history()
        waitFor(R.id.txtStatusAgendamento, "PENDENTE")
        Assert.assertEquals(1, control("count").getInt("count"))
        shot("historico_reaberto")
    }

    @Test
    fun CT017_empresa_edita_perfil_e_servico_persistidos() {
        login("empresa")
        clickId(R.id.btnEmpresaPerfil)
        waitFor(R.id.txtEmpresaPerfilStatus, "Perfil carregado")
        text(R.id.edtEmpresaNome, "Elite AutoDetail E2E revisada")
        clickScroll(R.id.btnSalvarPerfilEmpresa)
        waitFor(R.id.txtEmpresaPerfilStatus, "Perfil carregado")
        androidx.test.espresso.Espresso.pressBack()
        clickId(R.id.btnEmpresaPerfil)
        waitFor(R.id.edtEmpresaNome, "Elite AutoDetail E2E revisada")
        shot("perfil_persistido")
        androidx.test.espresso.Espresso.pressBack()
        clickId(R.id.btnEmpresaServicos)
        Thread.sleep(1500)
        onView(withId(R.id.btnAgendarServico)).perform(click())
        waitFor(R.id.edtServicoNome)
        text(R.id.edtServicoNome, "Lavagem E2E revisada")
        clickScroll(R.id.btnSalvarServico)
        waitFor(R.id.txtNomeServico, "Lavagem E2E revisada")
        onView(withId(R.id.txtNomeServico)).check(matches(withText("Lavagem E2E revisada")))
        clickId(R.id.btnAgendarServico)
        waitFor(R.id.edtServicoNome, "Lavagem E2E revisada")
        shot("servico_persistido")
    }

    @Test
    fun CT018_troca_cliente_isola_historico() {
        control("seed-pendente")
        login()
        history()
        waitFor(R.id.txtStatusAgendamento, "PENDENTE")
        androidx.test.espresso.Espresso.pressBack()
        logout()
        login("b")
        history()
        waitFor(R.id.txtEstadoVazioAgendamentos, "Você ainda não tem")
    }

    @Test
    fun CT026_catalogo_corresponde_api_real() {
        login()
        openBooking()
        onView(withId(R.id.spnServicoAgendamento)).check(matches(isDisplayed()))
        Assert.assertEquals(1, fixture.getInt("empresaId"))
        Assert.assertEquals(0, control("count").getInt("count"))
        shot("catalogo_api")
    }

    @Test
    fun CT036_mudanca_data_remove_horarios_antigos() {
        login()
        openBooking()
        selectSlot()
        date(fixture.getString("closedDate"))
        waitFor(R.id.txtAjudaHorarios, "Nenhum horário disponível")
        onView(withId(R.id.containerHorarios)).check { v, _ ->
            Assert.assertEquals(0, (v as android.view.ViewGroup).childCount)
        }
    }

    @Test
    fun CT045_jornada_reserva_pendente_no_banco() {
        login()
        openBooking()
        selectSlot()
        confirm()
        waitFor(R.id.txtDetalheNomeEmpresa)
        androidx.test.espresso.Espresso.pressBack()
        history()
        waitFor(R.id.txtStatusAgendamento, "PENDENTE")
        val db = control("count")
        Assert.assertEquals(1, db.getInt("count"))
        Assert.assertEquals("PENDENTE", db.getString("status"))
        shot("reserva_pendente")
        val row = db.getJSONObject("reserva")
        Assert.assertEquals(fixture.getJSONObject("a").getLong("id"), row.getLong("cliente_id"))
        Assert.assertEquals(fixture.getLong("empresaId"), row.getLong("empresa_id"))
        Assert.assertEquals(fixture.getLong("servicoId"), row.getLong("servico_id"))
        Assert.assertEquals(fixture.getString("date"), row.getString("data"))
        Assert.assertEquals("09:00:00", row.getString("hora"))
    }

    @Test
    fun CT046_cliente_concorrente_reserva_intervalo_carregado() {
        login()
        openBooking()
        selectSlot()
        control("remote-book")
        confirm()
        waitFor(R.id.txtAjudaHorarios, "Toque em um horário")
        Assert.assertEquals(1, control("count").getInt("count"))
        waitAbsent(withText("09:00"))
    }

    @Test
    fun CT054_empresa_confirma_conclui_cliente_acompanha() {
        control("seed-pendente")
        login("empresa")
        clickId(R.id.btnEmpresaAgendamentos)
        waitFor(R.id.txtStatusAgendamento, "PENDENTE")
        clickId(R.id.btnConfirmarAgendamentoItem)
        waitFor(R.id.txtStatusAgendamento, "CONFIRMADO")
        shot("confirmado")
        onView(withText("Concluir")).perform(click())
        waitFor(R.id.txtStatusAgendamento, "CONCLUIDO")
        Assert.assertEquals("CONCLUIDO", control("count").getString("status"))
        androidx.test.espresso.Espresso.pressBack()
        clickId(R.id.btnEmpresaSair)
        waitFor(R.id.edtEmail)
        login()
        history()
        waitFor(R.id.txtStatusAgendamento, "CONCLUIDO")
    }

    @Test
    fun CT062_avaliacao_cinco_unica_apos_conclusao() {
        control("seed-concluido")
        login()
        history()
        waitFor(R.id.txtStatusAgendamento, "CONCLUIDO")
        onView(withText("Avaliar")).perform(click())
        onView(withText("5 estrelas")).perform(click())
        Thread.sleep(2000)
        Assert.assertEquals(1, control("count").getInt("ratings"))
        Assert.assertEquals(5.0, control("count").getDouble("media"), 0.000001)
        onView(withText("Avaliar")).perform(click())
        onView(withText("5 estrelas")).perform(click())
        Thread.sleep(1500)
        Assert.assertEquals(1, control("count").getInt("ratings"))
    }

    @Test
    fun CT071_api_cai_antes_confirmacao_sem_reserva_remota() {
        login()
        openBooking()
        selectSlot()
        control("offline")
        confirm()
        waitFor(R.id.txtDetalheNomeEmpresa)
        Assert.assertEquals(0, control("count").getInt("count"))
        shot("falha_rede_sem_reserva")
        Assert.assertFalse(
            "Fallback não pode virar confirmação remota",
            control("count").getString("status") == "CONFIRMADO",
        )
        androidx.test.espresso.Espresso.pressBack()
        history()
        waitFor(R.id.txtStatusAgendamento, "LOCAL_NAO_CONFIRMADO")
        shot("registro_local_nao_confirmado")
    }

    @Test
    fun CT072_reconecta_atualiza_disponibilidade_sem_duplicata() {
        login()
        openBooking()
        selectSlot()
        control("offline")
        confirm()
        Thread.sleep(3000)
        control("online")
        control("remote-book")
        androidx.test.espresso.Espresso.pressBack()
        openBooking()
        date(fixture.getString("date"))
        waitFor(R.id.txtAjudaHorarios, "Toque em um horário")
        waitAbsent(withText("09:00"))
        Assert.assertEquals(1, control("count").getInt("count"))
        shot("agenda_recarregada")
    }

    private fun cadastro(nome: String, email: String, empresa: Boolean = false) {
        clickId(R.id.btnCadastrar)
        waitFor(R.id.edtNome)
        text(R.id.edtNome, nome)
        text(R.id.edtEmailCadastro, email)
        text(R.id.edtSenhaCadastro, "senha-ui-123")
        text(R.id.edtConfirmarSenha, "senha-ui-123")
        if (empresa) clickScroll(R.id.rbContaEmpresa)
        clickScroll(R.id.btnCriarConta)
    }

    @Test
    fun EXE001_cadastro_cliente_validacoes_e_persistencia() {
        clickId(R.id.btnCadastrar)
        waitFor(R.id.edtNome)
        clickScroll(R.id.btnCriarConta)
        Assert.assertEquals(0, control("count").getInt("cadastrosUi"))
        text(R.id.edtNome, "Cliente UI real de teste")
        text(R.id.edtEmailCadastro, "ui.cliente@example.test")
        text(R.id.edtSenhaCadastro, "senha-ui-123")
        text(R.id.edtConfirmarSenha, "diferente")
        clickScroll(R.id.btnCriarConta)
        Assert.assertEquals(0, control("count").getInt("cadastrosUi"))
        text(R.id.edtConfirmarSenha, "senha-ui-123")
        clickScroll(R.id.btnCriarConta)
        waitFor(R.id.txtSaudacaoCliente, "Cliente UI real de teste")
        Assert.assertEquals(1, control("count").getInt("cadastrosUi"))
        Assert.assertNotNull(SessionManager(inst.targetContext).tokenAtual())
        shot("cliente_cadastrado")
    }

    @Test
    fun EXE002_cadastro_empresa_cria_painel_e_perfil() {
        cadastro("Empresa UI real de teste", "ui.empresa@example.test", true)
        waitFor(R.id.btnEmpresaPerfil)
        Assert.assertEquals(1, control("count").getInt("cadastrosUi"))
        Assert.assertTrue((SessionManager(inst.targetContext).empresaIdAtual() ?: 0) > 1)
        clickId(R.id.btnEmpresaPerfil)
        waitFor(R.id.edtEmpresaNome, "Empresa UI real de teste")
        shot("empresa_cadastrada")
    }

    @Test
    fun EXE003_empresa_cria_remove_horario_e_valida_formato() {
        control("clear-horarios")
        login("empresa")
        clickId(R.id.btnEmpresaHorarios)
        waitFor(R.id.txtHorariosStatus, "Nenhum horário")
        text(R.id.edtHoraInicio, "25:99")
        text(R.id.edtHoraFim, "12:00")
        clickScroll(R.id.btnAdicionarHorario)
        Assert.assertEquals(0, control("count").getInt("horarios"))
        text(R.id.edtHoraInicio, "9:00")
        clickScroll(R.id.btnAdicionarHorario)
        waitFor(R.id.txtHorariosStatus, "1 faixa")
        Assert.assertEquals(1, control("count").getInt("horarios"))
        shot("horario_criado")
        onView(withText("Remover")).perform(scrollTo(), click())
        waitFor(R.id.txtHorariosStatus, "Nenhum horário")
        Assert.assertEquals(0, control("count").getInt("horarios"))
        shot("horario_removido")
    }

    @Test
    fun EXE004_empresa_cria_exclui_servico_e_valida_campos() {
        login("empresa")
        clickId(R.id.btnEmpresaServicos)
        waitFor(R.id.btnNovoServicoEmpresa)
        clickId(R.id.btnNovoServicoEmpresa)
        waitFor(R.id.edtServicoNome)
        clickScroll(R.id.btnSalvarServico)
        Assert.assertEquals(1, control("count").getInt("servicos"))
        text(R.id.edtServicoNome, "Polimento EXE")
        text(R.id.edtServicoDescricao, "Serviço adicional de teste")
        text(R.id.edtServicoPreco, "150,00")
        text(R.id.edtServicoDuracao, "45")
        clickScroll(R.id.btnSalvarServico)
        waitFor(R.id.txtStatusEmpresaServicos, "2 serviço")
        onView(allOf(withId(R.id.btnAgendarServico), hasSibling(withText("Polimento EXE"))))
            .perform(scrollTo(), click())
        waitFor(R.id.edtServicoNome, "Polimento EXE")
        Assert.assertEquals(2, control("count").getInt("servicos"))
        shot("servico_criado")
        clickScroll(R.id.btnExcluirServico)
        waitFor(R.id.txtStatusEmpresaServicos, "1 serviço")
        Assert.assertEquals(1, control("count").getInt("servicos"))
        waitAbsent(withText("Polimento EXE"))
        shot("servico_excluido")
    }

    @Test
    fun EXE005_favorito_remoto_sincroniza_lista_da_interface() {
        control("favoritar")
        login()
        clickId(R.id.nav_cliente_favoritos)
        waitFor(R.id.txtFavoritosResumo, "1 empresa")
        onView(withText("Elite AutoDetail E2E")).check(matches(isDisplayed()))
        Assert.assertEquals(1, control("count").getInt("favoritos"))
        shot("favorito_real")
        control("desfavoritar")
        androidx.test.espresso.Espresso.pressBack()
        clickId(R.id.nav_cliente_favoritos)
        waitFor(R.id.txtFavoritosResumo, "Você ainda não")
        Assert.assertEquals(0, control("count").getInt("favoritos"))
        shot("favorito_removido_remotamente")
    }

    @Test
    fun EXE006_catalogo_offline_distingue_dados_locais_e_reconecta() {
        login()
        control("offline")
        clickId(R.id.nav_cliente_perfil)
        waitFor(R.id.btnPerfilSair)
        androidx.test.espresso.Espresso.pressBack()
        val until = System.currentTimeMillis() + 15000
        while (true) {
            try {
                onView(withText("Elite AutoDetail")).perform(click())
                break
            } catch (t: Throwable) {
                if (System.currentTimeMillis() > until) throw t
                Thread.sleep(200)
            }
        }
        waitFor(R.id.txtDetalheNomeEmpresa, "Elite AutoDetail")
        shot("catalogo_local_temporario")
        androidx.test.espresso.Espresso.pressBack()
        clickId(R.id.nav_cliente_favoritos)
        waitFor(R.id.txtFavoritosResumo, "fallback local")
        control("online")
        androidx.test.espresso.Espresso.pressBack()
        waitFor(R.id.txtNomeEmpresa, "Elite AutoDetail E2E")
        shot("catalogo_remoto_recarregado")
        Assert.assertEquals(0, control("count").getInt("count"))
    }

    @Test
    fun EXE007_empresa_horario_offline_nao_persiste_e_recupera() {
        login("empresa")
        control("offline")
        clickId(R.id.btnEmpresaHorarios)
        waitFor(R.id.txtHorariosStatus, "Backend indisponível")
        text(R.id.edtHoraInicio, "14:00")
        text(R.id.edtHoraFim, "16:00")
        clickScroll(R.id.btnAdicionarHorario)
        waitFor(R.id.txtHorariosStatus, "Backend indisponível")
        Assert.assertEquals(1, control("count").getInt("horarios"))
        shot("horario_sem_confirmacao_remota")
        control("online")
        androidx.test.espresso.Espresso.pressBack()
        clickId(R.id.btnEmpresaHorarios)
        waitFor(R.id.txtHorariosStatus, "1 faixa")
        shot("horarios_recuperados")
    }

    @Test
    fun EXE008_empresa_recusa_cliente_visualiza_resultado() {
        control("seed-pendente")
        login("empresa")
        clickId(R.id.btnEmpresaAgendamentos)
        waitFor(R.id.txtStatusAgendamento, "PENDENTE")
        clickId(R.id.btnRecusarAgendamentoItem)
        waitFor(R.id.txtStatusAgendamento, "RECUSADO")
        Assert.assertEquals("RECUSADO", control("count").getString("status"))
        androidx.test.espresso.Espresso.pressBack()
        clickId(R.id.btnEmpresaSair)
        waitFor(R.id.edtEmail)
        login()
        history()
        waitFor(R.id.txtStatusAgendamento, "RECUSADO")
        shot("recusa_sincronizada")
    }

    @Test
    fun EXE009_login_invalido_offline_e_recuperacao() {
        clickId(R.id.btnEntrar)
        Assert.assertNull(SessionManager(inst.targetContext).tokenAtual())
        text(R.id.edtEmail, "cliente.a@example.test")
        text(R.id.edtSenha, "senha-errada")
        control("clear-events")
        clickId(R.id.btnEntrar)
        waitEvent("/api/auth/login", 401)
        Assert.assertNull(SessionManager(inst.targetContext).tokenAtual())
        onView(withId(R.id.edtEmail)).check(matches(isDisplayed()))
        shot("credencial_recusada")
        control("offline")
        control("clear-events")
        text(R.id.edtSenha, "senha-e2e-123")
        clickId(R.id.btnEntrar)
        waitEvent("/api/auth/login", 0)
        Assert.assertNull(SessionManager(inst.targetContext).tokenAtual())
        shot("login_sem_conexao")
        control("online")
        login()
        Assert.assertNotNull(SessionManager(inst.targetContext).tokenAtual())
        shot("login_recuperado")
    }

    @Test
    fun EXE010_reserva_exige_nome_data_hora_e_consentimento() {
        login()
        openBooking()
        text(R.id.edtNomeCliente, "")
        confirm()
        Assert.assertEquals(0, control("count").getInt("count"))
        text(R.id.edtNomeCliente, "Cliente E2E A")
        confirm()
        Assert.assertEquals(0, control("count").getInt("count"))
        date(fixture.getString("date"))
        waitFor(R.id.txtAjudaHorarios, "Toque em um horário")
        confirm()
        Assert.assertEquals(0, control("count").getInt("count"))
        onView(withText("09:00")).perform(scrollTo(), click())
        confirm()
        Assert.assertEquals(0, control("count").getInt("count"))
        clickScroll(R.id.cbConfirmacao)
        confirm()
        waitFor(R.id.txtDetalheNomeEmpresa)
        Assert.assertEquals(1, control("count").getInt("count"))
        Assert.assertEquals("PENDENTE", control("count").getString("status"))
        shot("reserva_apos_validacoes")
    }

    @Test
    fun EXE011_perfil_offline_nao_confirma_gravacao_e_recupera() {
        login("empresa")
        clickId(R.id.btnEmpresaPerfil)
        waitFor(R.id.txtEmpresaPerfilStatus, "Perfil carregado")
        text(R.id.edtEmpresaNome, "Perfil recuperado E2E")
        text(R.id.edtEmpresaCidade, "")
        text(R.id.edtEmpresaEstado, "")
        text(R.id.edtEmpresaLatitude, "")
        text(R.id.edtEmpresaLongitude, "")
        control("offline")
        clickScroll(R.id.btnSalvarPerfilEmpresa)
        waitFor(R.id.txtEmpresaPerfilStatus, "Não foi salvo")
        Assert.assertEquals("Elite AutoDetail E2E", control("count").getString("empresaNome"))
        shot("perfil_nao_gravado")
        control("online")
        clickScroll(R.id.btnSalvarPerfilEmpresa)
        waitFor(R.id.txtEmpresaPerfilStatus, "Perfil carregado")
        Assert.assertEquals("Perfil recuperado E2E", control("count").getString("empresaNome"))
        waitFor(R.id.edtEmpresaCidade, "São Paulo")
        waitFor(R.id.edtEmpresaEstado, "SP")
        shot("perfil_recuperado")
        clickScroll(R.id.btnGerenciarHorariosEmpresa)
        waitFor(R.id.txtHorariosStatus, "1 faixa")
    }

    @Test
    fun EXE012_servico_sem_conexao_preserva_dados_apos_editar_excluir() {
        login("empresa")
        clickId(R.id.btnEmpresaServicos)
        waitFor(R.id.txtStatusEmpresaServicos, "1 serviço")
        onView(withId(R.id.btnAgendarServico)).perform(click())
        waitFor(R.id.edtServicoNome)
        text(R.id.edtServicoNome, "Mudanca local nao enviada")
        control("offline")
        control("clear-events")
        clickScroll(R.id.btnSalvarServico)
        waitEvent("/api/servicos/1", 0, "PUT")
        waitFor(R.id.txtServicoFormStatus, "Backend indisponível")
        Assert.assertEquals("Lavagem E2E", control("count").getString("servicoNome"))
        Assert.assertEquals(1, control("count").getInt("servicos"))
        shot("edicao_servico_sem_conexao")
        control("clear-events")
        clickScroll(R.id.btnExcluirServico)
        waitEvent("/api/servicos/1", 0, "DELETE")
        Assert.assertEquals(1, control("count").getInt("servicos"))
        shot("exclusao_nao_confirmada")
        control("online")
        androidx.test.espresso.Espresso.pressBack()
        waitFor(R.id.txtNomeServico, "Lavagem E2E")
        Assert.assertEquals(1, control("count").getInt("servicos"))
    }

    @Test
    fun EXE014_navegacao_empresa_e_cliente_reabre_telas() {
        login("empresa")
        clickId(R.id.nav_empresa_agenda)
        waitFor(R.id.txtTituloListaAgendamentos, "Agendamentos recebidos")
        clickId(R.id.btnVoltarListaAgendamentos)
        clickId(R.id.nav_empresa_servicos)
        waitFor(R.id.txtStatusEmpresaServicos, "1 serviço")
        clickId(R.id.btnVoltarEmpresaServicos)
        clickId(R.id.nav_empresa_perfil)
        waitFor(R.id.txtEmpresaPerfilStatus, "Perfil carregado")
        clickId(R.id.btnVoltarPerfilEmpresa)
        clickId(R.id.btnEmpresaSair)
        waitFor(R.id.edtEmail)
        login()
        clickId(R.id.nav_cliente_perfil)
        waitFor(R.id.txtPerfilClienteEmail, "cliente.a@example.test")
        clickScroll(R.id.btnPerfilHistorico)
        waitFor(R.id.txtTituloListaAgendamentos, "Meu histórico")
        clickId(R.id.btnVoltarListaAgendamentos)
        clickScroll(R.id.btnPerfilFavoritos)
        waitFor(R.id.txtFavoritosResumo, "Você ainda não")
        clickId(R.id.btnVoltarFavoritos)
        clickId(R.id.btnVoltarPerfilCliente)
        waitFor(R.id.txtSaudacaoCliente)
        clickId(R.id.chipUsarLocalizacao)
        waitFor(R.id.txtNomeEmpresa, "Elite AutoDetail E2E")
        shot("navegacao_e_localizacao")
    }

    @Test
    fun EXE015_perfil_http500_nao_confirma_gravacao() {
        login("empresa")
        fault("/api/empresas/1")
        clickId(R.id.btnEmpresaPerfil)
        waitFor(R.id.txtEmpresaPerfilStatus, "Não foi possível carregar")
        control("fault-clear")
        clickId(R.id.btnVoltarPerfilEmpresa)
        clickId(R.id.btnEmpresaPerfil)
        waitFor(R.id.txtEmpresaPerfilStatus, "Perfil carregado")
        text(R.id.edtEmpresaNome, "")
        clickScroll(R.id.btnSalvarPerfilEmpresa)
        Assert.assertEquals("Elite AutoDetail E2E", control("count").getString("empresaNome"))
        text(R.id.edtEmpresaNome, "Nome não confirmado")
        fault("/api/empresas/1", 500, "PUT")
        clickScroll(R.id.btnSalvarPerfilEmpresa)
        waitFor(R.id.txtEmpresaPerfilStatus, "Erro ao salvar")
        Assert.assertEquals("Elite AutoDetail E2E", control("count").getString("empresaNome"))
        shot("perfil_http500_preservado")
    }

    @Test
    fun EXE016_servicos_http500_e_sem_conexao_nao_apagam_catalogo() {
        login("empresa")
        fault("/api/empresas/1/servicos")
        clickId(R.id.btnEmpresaServicos)
        waitFor(R.id.txtStatusEmpresaServicos, "Não foi possível carregar")
        control("fault-clear")
        clickId(R.id.btnVoltarEmpresaServicos)
        control("offline")
        clickId(R.id.btnEmpresaServicos)
        waitFor(R.id.txtStatusEmpresaServicos, "Backend indisponível")
        Assert.assertEquals(1, control("count").getInt("servicos"))
        control("online")
        clickId(R.id.btnVoltarEmpresaServicos)
        clickId(R.id.btnEmpresaServicos)
        waitFor(R.id.txtNomeServico, "Lavagem E2E")
        shot("catalogo_recuperado")
    }

    @Test
    fun EXE017_edicao_e_exclusao_servico_http500_preservam_dados() {
        login("empresa")
        clickId(R.id.btnEmpresaServicos)
        waitFor(R.id.txtNomeServico, "Lavagem E2E")
        clickId(R.id.btnAgendarServico)
        waitFor(R.id.edtServicoNome)
        text(R.id.edtServicoNome, "Alteração recusada")
        fault("/api/servicos/1", 500, "PUT")
        clickScroll(R.id.btnSalvarServico)
        waitFor(R.id.txtServicoFormStatus, "Erro ao salvar")
        Assert.assertEquals("Lavagem E2E", control("count").getString("servicoNome"))
        fault("/api/servicos/1", 500, "DELETE")
        clickScroll(R.id.btnExcluirServico)
        waitFor(R.id.txtServicoFormStatus, "Não foi possível excluir")
        Assert.assertEquals(1, control("count").getInt("servicos"))
        shot("servico_http500_preservado")
    }

    @Test
    fun EXE018_horarios_http500_e_remocao_sem_rede_preservam_faixa() {
        login("empresa")
        fault("/api/empresas/1/horarios")
        clickId(R.id.btnEmpresaHorarios)
        waitFor(R.id.txtHorariosStatus, "Erro ao carregar")
        control("fault-clear")
        androidx.test.espresso.Espresso.pressBack()
        clickId(R.id.btnEmpresaHorarios)
        waitFor(R.id.txtHorariosStatus, "1 faixa")
        fault("/api/empresas/1/horarios", 500, "POST")
        text(R.id.edtHoraInicio, "14:00")
        text(R.id.edtHoraFim, "15:00")
        clickScroll(R.id.btnAdicionarHorario)
        waitFor(R.id.txtHorariosStatus, "Erro ao adicionar")
        Assert.assertEquals(1, control("count").getInt("horarios"))
        control("offline")
        control("clear-events")
        onView(withText("Remover")).perform(scrollTo(), click())
        waitEvent("/api/horarios/", 0, "DELETE")
        Assert.assertEquals(1, control("count").getInt("horarios"))
        shot("horario_preservado_sem_rede")
    }

    @Test
    fun EXE019_confirmacao_http500_e_recusa_offline_nao_alteram_servidor() {
        control("seed-pendente")
        login("empresa")
        clickId(R.id.btnEmpresaAgendamentos)
        waitFor(R.id.txtStatusAgendamento, "PENDENTE")
        fault("/api/agendamentos/1/confirmar", 500, "PUT")
        control("clear-events")
        clickId(R.id.btnConfirmarAgendamentoItem)
        waitEvent("/api/agendamentos/1/confirmar", 500, "PUT")
        waitFor(R.id.txtEstadoVazioAgendamentos, "Nenhum agendamento")
        Assert.assertEquals("PENDENTE", control("count").getString("status"))
        control("fault-clear")
        androidx.test.espresso.Espresso.pressBack()
        clickId(R.id.btnEmpresaAgendamentos)
        waitFor(R.id.txtStatusAgendamento, "PENDENTE")
        control("offline")
        control("clear-events")
        clickId(R.id.btnRecusarAgendamentoItem)
        waitEvent("/api/agendamentos/1/recusar", 0, "PUT")
        waitFor(R.id.txtEstadoVazioAgendamentos, "Nenhum agendamento")
        Assert.assertEquals("PENDENTE", control("count").getString("status"))
        shot("status_remoto_nao_alterado")
    }

    @Test
    fun EXE020_conclusao_http500_e_offline_permanecem_confirmadas() {
        control("seed-pendente")
        login("empresa")
        clickId(R.id.btnEmpresaAgendamentos)
        waitFor(R.id.txtStatusAgendamento, "PENDENTE")
        clickId(R.id.btnConfirmarAgendamentoItem)
        waitFor(R.id.txtStatusAgendamento, "CONFIRMADO")
        fault("/api/agendamentos/1/concluir", 500, "PUT")
        control("clear-events")
        onView(withText("Concluir")).perform(click())
        waitEvent("/api/agendamentos/1/concluir", 500, "PUT")
        Assert.assertEquals("CONFIRMADO", control("count").getString("status"))
        control("fault-clear")
        control("offline")
        control("clear-events")
        onView(withText("Concluir")).perform(click())
        waitEvent("/api/agendamentos/1/concluir", 0, "PUT")
        Assert.assertEquals("CONFIRMADO", control("count").getString("status"))
        shot("conclusao_nao_confirmada")
    }

    @Test
    fun EXE021_avaliacao_http500_e_offline_nao_sao_registradas() {
        control("seed-concluido")
        login()
        history()
        waitFor(R.id.txtStatusAgendamento, "CONCLUIDO")
        fault("/api/avaliacoes", 500, "POST")
        control("clear-events")
        onView(withText("Avaliar")).perform(click())
        onView(withText("5 estrelas")).perform(click())
        waitEvent("/api/avaliacoes", 500)
        Assert.assertEquals(0, control("count").getInt("ratings"))
        control("fault-clear")
        control("offline")
        control("clear-events")
        onView(withText("Avaliar")).perform(click())
        onView(withText("5 estrelas")).perform(click())
        waitEvent("/api/avaliacoes", 0)
        Assert.assertEquals(0, control("count").getInt("ratings"))
        Assert.assertEquals(0.0, control("count").getDouble("media"), 0.000001)
        shot("avaliacao_nao_enviada")
    }

    @Test
    fun EXE022_cadastro_duplicado_e_sem_rede_nao_criam_sessao() {
        cadastro("Cliente duplicado", "cliente.a@example.test")
        waitEvent("/api/auth/register/cliente", 400)
        Assert.assertNull(SessionManager(inst.targetContext).tokenAtual())
        control("offline")
        control("clear-events")
        text(R.id.edtEmailCadastro, "ui.offline@example.test")
        clickScroll(R.id.btnCriarConta)
        waitEvent("/api/auth/register/cliente", 0)
        Assert.assertNull(SessionManager(inst.targetContext).tokenAtual())
        Assert.assertEquals(0, control("count").getInt("cadastrosUi"))
        shot("cadastro_nao_confirmado")
    }

    @Test
    fun EXE023_favoritos_http500_e_servicos_indisponiveis() {
        login()
        fault("/api/favoritos/me")
        clickId(R.id.nav_cliente_favoritos)
        waitFor(R.id.txtFavoritosResumo, "fallback local")
        onView(withText("Elite AutoDetail")).perform(click())
        waitFor(R.id.txtDetalheNomeEmpresa, "Elite AutoDetail E2E")
        clickId(R.id.btnVoltarDetalhe)
        clickId(R.id.btnVoltarFavoritos)
        control("fault-clear")
        fault("/api/empresas/1/servicos")
        control("clear-events")
        onView(withText("Elite AutoDetail E2E")).perform(click())
        waitFor(R.id.txtDetalheNomeEmpresa, "Elite AutoDetail E2E")
        waitEvent("/api/empresas/1/servicos", 500, "GET")
        val until = System.currentTimeMillis() + 15000
        while (true) {
            try {
                onView(withId(R.id.recyclerServicosEmpresa)).check { v, _ ->
                    Assert.assertEquals(
                        0,
                        (v as androidx.recyclerview.widget.RecyclerView).adapter!!.itemCount,
                    )
                }
                break
            } catch (t: Throwable) {
                if (System.currentTimeMillis() > until) throw t
                Thread.sleep(150)
            }
        }
        Assert.assertEquals(0, control("count").getInt("count"))
        shot("detalhe_sem_servico_remoto")
    }

    @Test
    fun EXE024_empresa_sem_servico_e_agenda_nao_inventa_disponibilidade() {
        cadastro("Empresa vazia UI", "ui.vazia@example.test", true)
        waitFor(R.id.btnEmpresaServicos)
        clickId(R.id.btnEmpresaServicos)
        waitFor(R.id.txtStatusEmpresaServicos, "Nenhum serviço")
        clickId(R.id.btnVoltarEmpresaServicos)
        clickId(R.id.btnEmpresaHorarios)
        waitFor(R.id.txtHorariosStatus, "Nenhum horário")
        shot("empresa_sem_catalogo_nem_agenda")
    }

    @Test
    fun EXE025_email_invalido_recusado_pela_api_sem_criar_sessao() {
        cadastro("Cliente inválido", "email-sem-arroba")
        waitEvent("/api/auth/register/cliente", 400)
        Assert.assertNull(SessionManager(inst.targetContext).tokenAtual())
        Assert.assertEquals(0, control("count").getInt("cadastrosUi"))
        shot("email_invalido_recusado")
    }

    @Test
    fun EXE026_faixa_horaria_invertida_recusada_no_servidor() {
        login("empresa")
        clickId(R.id.btnEmpresaHorarios)
        waitFor(R.id.txtHorariosStatus, "1 faixa")
        text(R.id.edtHoraInicio, "14:00")
        text(R.id.edtHoraFim, "12:00")
        control("clear-events")
        clickScroll(R.id.btnAdicionarHorario)
        waitEvent("/api/empresas/1/horarios", 400)
        waitFor(R.id.txtHorariosStatus, "Erro ao adicionar")
        Assert.assertEquals(1, control("count").getInt("horarios"))
        shot("faixa_invertida_recusada")
    }

    @Test
    fun EXE027_perfil_valida_sessao_e_preserva_token_apos_auth_me() {
        login()
        val original = SessionManager(inst.targetContext).tokenAtual()
        control("clear-events")
        clickId(R.id.nav_cliente_perfil)
        waitEvent("/api/auth/me", 200, "GET")
        waitFor(R.id.txtPerfilClienteRole, "sessão validada")
        Assert.assertEquals(original, SessionManager(inst.targetContext).tokenAtual())
        waitFor(R.id.txtPerfilClienteEmail, "cliente.a@example.test")
        clickId(R.id.btnVoltarPerfilCliente)
        fault("/api/auth/me", 401)
        clickId(R.id.nav_cliente_perfil)
        waitFor(R.id.edtEmail)
        Assert.assertNull(SessionManager(inst.targetContext).tokenAtual())
        shot("sessao_recusada_redirecionada")
    }

    @Test
    fun EXE028_perfil_protegido_nao_reabre_apos_logout() {
        login()
        logout()
        inst.runOnMainSync {
            inst.targetContext.startActivity(
                Intent(inst.targetContext, ClientePerfilActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
        waitFor(R.id.edtEmail)
        Assert.assertNull(SessionManager(inst.targetContext).tokenAtual())
        shot("perfil_sem_sessao_bloqueado")
    }

    @Test
    fun EXE031_referencia_empresa_inexistente_retorna_a_tela_inicial() {
        login()
        control("clear-events")
        inst.runOnMainSync {
            inst.targetContext.startActivity(
                Intent(inst.targetContext, EmpresaDetalheActivity::class.java)
                    .putExtra(EmpresaDetalheActivity.EXTRA_EMPRESA_ID, 999999)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
        waitEvent("/api/empresas/999999", 400, "GET")
        waitFor(R.id.txtSaudacaoCliente)
        waitAbsent(withId(R.id.txtDetalheNomeEmpresa))
        onView(withId(R.id.txtSaudacaoCliente)).check(matches(isDisplayed()))
        Assert.assertEquals(0, control("count").getInt("count"))
        Assert.assertNotNull(SessionManager(inst.targetContext).tokenAtual())
        shot("referencia_obsoleta_retorno_seguro")
    }

    @Test
    fun EXE030_servico_desativado_durante_agendamento_nao_gera_reserva() {
        login()
        openBooking()
        selectSlot()
        control("desativar-servico")
        control("clear-events")
        confirm()
        waitEvent("/api/agendamentos", 400)
        Assert.assertEquals(0, control("count").getInt("count"))
        Assert.assertEquals(0, control("count").getInt("servicos"))
        waitFor(R.id.txtAjudaHorarios, "Nenhum horário")
        shot("servico_desativado_sem_reserva")
    }

    @Test
    fun EXE029_resposta_atrasada_do_perfil_nao_restaura_sessao_encerrada() {
        login()
        control("delay?path=%2Fapi%2Fauth%2Fme&ms=2000")
        clickId(R.id.nav_cliente_perfil)
        waitFor(R.id.btnPerfilSair)
        clickScroll(R.id.btnPerfilSair)
        waitFor(R.id.edtEmail)
        Assert.assertNull(SessionManager(inst.targetContext).tokenAtual())
        Thread.sleep(2600)
        Assert.assertNull(
            "Callback de uma sessão encerrada não pode autenticar novamente",
            SessionManager(inst.targetContext).tokenAtual(),
        )
        shot("callback_antigo_ignorado")
    }
}
