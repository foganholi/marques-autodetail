package com.MatheusFoganholi.marquesautodetail.adapter

import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView

/** Integra a apresentação do catálogo à mesma lista que exibe todos os cartões das empresas. */
class CabecalhoEmpresasAdapter(private val cabecalho: View) :
    RecyclerView.Adapter<CabecalhoEmpresasAdapter.ViewHolder>() {

    class ViewHolder(view: View) : RecyclerView.ViewHolder(view)

    init {
        setHasStableIds(true)
    }

    override fun getItemId(position: Int) = 0L

    override fun getItemCount() = 1

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = ViewHolder(cabecalho)

    override fun onBindViewHolder(holder: ViewHolder, position: Int) = Unit
}
