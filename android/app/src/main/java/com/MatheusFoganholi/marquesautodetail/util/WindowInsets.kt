/**
 * Aplica as margens das barras do sistema ao conteúdo da tela para impedir que controles fiquem
 * encobertos no Android.
 */
package com.MatheusFoganholi.marquesautodetail.util

import android.app.Activity
import android.view.ViewGroup
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat

/** Protege o conteúdo das barras do sistema, inclusive no Android com edge-to-edge obrigatório. */
fun Activity.ajustarBarrasDoSistema() {
    WindowCompat.setDecorFitsSystemWindows(window, false)
    val root = findViewById<ViewGroup>(android.R.id.content).getChildAt(0)
    val params = root.layoutParams as ViewGroup.MarginLayoutParams
    val left = params.leftMargin
    val top = params.topMargin
    val right = params.rightMargin
    val bottom = params.bottomMargin
    ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
        val bars =
            insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime())
        val margins = view.layoutParams as ViewGroup.MarginLayoutParams
        margins.setMargins(
            left + bars.left,
            top + bars.top,
            right + bars.right,
            bottom + bars.bottom,
        )
        view.layoutParams = margins
        insets
    }
    ViewCompat.requestApplyInsets(root)
}
