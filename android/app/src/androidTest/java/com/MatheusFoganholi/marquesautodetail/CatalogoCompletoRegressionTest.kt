package com.MatheusFoganholi.marquesautodetail

import android.Manifest
import android.graphics.Rect
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.Espresso.pressBack
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.action.ViewActions.swipeDown
import androidx.test.espresso.action.GeneralSwipeAction
import androidx.test.espresso.action.CoordinatesProvider
import androidx.test.espresso.action.Press
import androidx.test.espresso.action.Swipe
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.MatheusFoganholi.marquesautodetail.dto.AuthResponse
import com.MatheusFoganholi.marquesautodetail.dto.JsonContracts
import com.MatheusFoganholi.marquesautodetail.ui.ClienteHomeActivity
import com.MatheusFoganholi.marquesautodetail.util.SessionManager
import java.net.HttpURLConnection
import java.net.URL
import java.io.FileInputStream
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Regressão adicional: quatro empresas acessíveis por gesto após duas reservas e navegação. */
@RunWith(AndroidJUnit4::class)
class CatalogoCompletoRegressionTest {
    private val inst = InstrumentationRegistry.getInstrumentation()

    private fun control(path: String): JSONObject {
        val connection = URL("http://10.0.2.2:18082/$path").openConnection() as HttpURLConnection
        connection.connectTimeout = 15000
        connection.readTimeout = 30000
        check(connection.responseCode == 200)
        return JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
    }

    private fun conferirRolagem(scenario: ActivityScenario<ClienteHomeActivity>, esperadas: Set<String>) {
        repeat(4) { onView(withId(R.id.recyclerEmpresasProximas)).perform(swipeDown()) }
        val vistas = mutableSetOf<String>()
        val estados = mutableListOf<String>()
        val deslizar = GeneralSwipeAction(Swipe.SLOW,
            CoordinatesProvider { view ->
                val p = IntArray(2); view.getLocationOnScreen(p)
                floatArrayOf(p[0] + view.width * 0.5f, p[1] + view.height * 0.75f)
            },
            CoordinatesProvider { view ->
                val p = IntArray(2); view.getLocationOnScreen(p)
                floatArrayOf(p[0] + view.width * 0.5f, p[1] + view.height * 0.4f)
            }, Press.FINGER)
        repeat(8) {
            scenario.onActivity { activity ->
                val lista = activity.findViewById<RecyclerView>(R.id.recyclerEmpresasProximas)
                for (indice in 0 until lista.childCount) {
                    val nome = lista.getChildAt(indice).findViewById<TextView>(R.id.txtNomeEmpresa)
                    if (nome != null && nome.getGlobalVisibleRect(Rect())) vistas.add(nome.text.toString())
                }
                estados.add("offset=${lista.computeVerticalScrollOffset()}, total=${lista.adapter?.itemCount}, vistas=$vistas")
            }
            // Gestos curtos e lentos evitam saltar um cartão entre duas observações da tela.
            onView(withId(R.id.recyclerEmpresasProximas)).perform(deslizar)
        }
        assertTrue("Empresas esperadas: $esperadas; alcançadas: $vistas; estados: $estados", vistas.containsAll(esperadas))
    }

    @Test
    fun REG001_quatro_empresas_apos_duas_reservas_e_retorno() {
        // As fixtures e as reservas são criadas pela API real no PostgreSQL exclusivo de testes.
        control("reset")
        val fixture = control("seed-catalogo-com-reservas")
        val nomes = fixture.getJSONArray("nomesEmpresas")
        val esperadas = (0 until nomes.length()).map { nomes.getString(it) }.toSet()
        assertEquals(4, esperadas.size)
        assertEquals(2, control("count").getInt("count"))
        inst.uiAutomation.grantRuntimePermission(inst.targetContext.packageName, Manifest.permission.ACCESS_FINE_LOCATION)
        inst.uiAutomation.grantRuntimePermission(inst.targetContext.packageName, Manifest.permission.ACCESS_COARSE_LOCATION)
        val auth = JsonContracts.create().fromJson(fixture.getJSONObject("a").toString(), AuthResponse::class.java)
        inst.runOnMainSync { SessionManager(inst.targetContext).salvarAuth(auth) }
        ActivityScenario.launch(ClienteHomeActivity::class.java).use { scenario ->
            val deadline = System.currentTimeMillis() + 15000
            var quantidade = 0
            while (quantidade < 4 && System.currentTimeMillis() < deadline) {
                scenario.onActivity { quantidade = it.findViewById<RecyclerView>(R.id.recyclerEmpresasProximas).adapter?.itemCount ?: 0 }
                Thread.sleep(200)
            }
            conferirRolagem(scenario, esperadas)
            onView(withId(R.id.nav_cliente_perfil)).perform(click())
            pressBack()
            conferirRolagem(scenario, esperadas)
            onView(withId(R.id.nav_cliente_historico)).perform(click())
            pressBack()
            conferirRolagem(scenario, esperadas)
            assertEquals("A navegação deve preservar as duas reservas", 2, control("count").getInt("count"))
            inst.uiAutomation.executeShellCommand("mkdir -p /sdcard/elite_e2e_evidencias").use { descriptor ->
                FileInputStream(descriptor.fileDescriptor).use { it.readBytes() }
            }
            inst.uiAutomation.executeShellCommand("screencap -p /sdcard/elite_e2e_evidencias/REG001_catalogo_completo.png").use { descriptor ->
                FileInputStream(descriptor.fileDescriptor).use { it.readBytes() }
            }
        }
    }
}
