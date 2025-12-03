package com.marketlink.adapters;

import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.chip.Chip;
import com.marketlink.R;
import com.marketlink.models.Pedido;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class PedidoAdapter extends RecyclerView.Adapter<PedidoAdapter.PedidoViewHolder> {

    private List<Pedido> pedidos;
    private OnPedidoActionListener listener;

    public interface OnPedidoActionListener {
        void onPedidoClick(Pedido pedido);
        void onVerDetalleClick(Pedido pedido);
        void onCallClick(Pedido pedido);
        void onMapClick(Pedido pedido);
    }

    public PedidoAdapter(List<Pedido> pedidos, OnPedidoActionListener listener) {
        this.pedidos = pedidos;
        this.listener = listener;
    }

    public void updateList(List<Pedido> newPedidos) {
        this.pedidos = newPedidos;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public PedidoViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_pedido_card, parent, false);
        return new PedidoViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull PedidoViewHolder holder, int position) {
        Pedido pedido = pedidos.get(position);
        holder.bind(pedido, listener);
    }

    @Override
    public int getItemCount() {
        return pedidos.size();
    }

    static class PedidoViewHolder extends RecyclerView.ViewHolder {
        private MaterialCardView cardPedido;
        private TextView tvDate;
        private TextView tvTime;
        private TextView tvProductosPreview;
        private TextView tvTotal;
        private Chip chipStatus;
        private MaterialButton btnVerDetalle;
        private LinearLayout layoutActions;
        private MaterialButton btnCall;
        private MaterialButton btnMap;

        public PedidoViewHolder(@NonNull View itemView) {
            super(itemView);
            cardPedido = itemView.findViewById(R.id.card_pedido);
            tvDate = itemView.findViewById(R.id.tv_date);
            tvTime = itemView.findViewById(R.id.tv_time);
            tvProductosPreview = itemView.findViewById(R.id.tv_productos_preview);
            tvTotal = itemView.findViewById(R.id.tv_total);
            chipStatus = itemView.findViewById(R.id.chip_status);
            btnVerDetalle = itemView.findViewById(R.id.btn_ver_detalle);
            layoutActions = itemView.findViewById(R.id.layout_actions);
            btnCall = itemView.findViewById(R.id.btn_call);
            btnMap = itemView.findViewById(R.id.btn_map);
        }

        public void bind(Pedido pedido, OnPedidoActionListener listener) {
            // Formatear fecha de manera clara para el cliente
            if (pedido.getFechaCreacion() != null) {
                try {
                    // Formato de fecha legible: "Martes, 2 de Diciembre de 2025"
                    SimpleDateFormat dateFormat = new SimpleDateFormat("EEEE, d 'de' MMMM 'de' yyyy", new Locale("es", "BO"));
                    tvDate.setText(dateFormat.format(pedido.getFechaCreacion()));
                    
                    // Formato de hora: "10:30 AM"
                    SimpleDateFormat timeFormat = new SimpleDateFormat("hh:mm a", new Locale("es", "BO"));
                    tvTime.setText(timeFormat.format(pedido.getFechaCreacion()));
                } catch (Exception e) {
                    tvDate.setText("Fecha no disponible");
                    tvTime.setText("");
                }
            } else {
                tvDate.setText("Fecha no disponible");
                tvTime.setText("");
            }
            
            // Formatear precio
            tvTotal.setText(String.format("Bs. %.2f", pedido.getTotal()));
            chipStatus.setText(pedido.getEstado());
            
            // Mostrar preview de productos (máximo 2 nombres)
            if (pedido.getItems() != null && !pedido.getItems().isEmpty()) {
                StringBuilder productosText = new StringBuilder();
                int totalItems = pedido.getItems().size();
                int itemsToShow = Math.min(2, totalItems);
                
                for (int i = 0; i < itemsToShow; i++) {
                    com.marketlink.models.PedidoItem item = pedido.getItems().get(i);
                    if (item.getNombreProducto() != null && !item.getNombreProducto().isEmpty()) {
                        if (productosText.length() > 0) {
                            productosText.append(", ");
                        }
                        productosText.append(item.getNombreProducto());
                    }
                }
                
                // Si hay más de 2 productos, agregar "y X más"
                if (totalItems > 2) {
                    int restantes = totalItems - 2;
                    productosText.append(" y ").append(restantes).append(" más");
                }
                
                tvProductosPreview.setText(productosText.toString());
                tvProductosPreview.setVisibility(View.VISIBLE);
            } else {
                tvProductosPreview.setVisibility(View.GONE);
            }

            // Set stroke color and width on MaterialCardView based on status
            int strokeColor;
            int strokeWidth = 6; // 6dp stroke width
            int chipBgColor;
            int chipTextColor = ContextCompat.getColor(itemView.getContext(), R.color.white);

            String estado = pedido.getEstado();
            if (estado == null)
                estado = "Pendiente";

            if (estado.equals("Pendiente")) {
                strokeColor = ContextCompat.getColor(itemView.getContext(), R.color.colorWarning);
                chipBgColor = R.color.colorWarning;
            } else if (estado.equals("Entregado")) {
                strokeColor = ContextCompat.getColor(itemView.getContext(), R.color.colorSuccess);
                chipBgColor = R.color.colorSuccess;
            } else if (estado.equals("En Curso") || estado.equals("En Ruta")) {
                strokeColor = ContextCompat.getColor(itemView.getContext(), R.color.colorPrimary);
                chipBgColor = R.color.colorPrimary;
            } else {
                // Cancelado
                strokeColor = ContextCompat.getColor(itemView.getContext(), R.color.colorOnSurface);
                chipBgColor = R.color.colorOnSurface;
            }

            // Apply stroke to MaterialCardView
            cardPedido.setStrokeWidth(strokeWidth);
            cardPedido.setStrokeColor(strokeColor);

            // Set chip colors
            chipStatus.setChipBackgroundColorResource(chipBgColor);
            chipStatus.setTextColor(chipTextColor);

            // Show/hide contextual actions based on status
            if (estado.equals("Pendiente") || estado.equals("En Curso")
                    || estado.equals("En Ruta")) {
                layoutActions.setVisibility(View.VISIBLE);
            } else {
                layoutActions.setVisibility(View.GONE);
            }

            // Botón Ver Detalle
            btnVerDetalle.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onVerDetalleClick(pedido);
                }
            });

            btnCall.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onCallClick(pedido);
                }
            });

            btnMap.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onMapClick(pedido);
                }
            });
        }
    }
}
