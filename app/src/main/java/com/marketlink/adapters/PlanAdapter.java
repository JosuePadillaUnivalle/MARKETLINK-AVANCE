package com.marketlink.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.card.MaterialCardView;
import com.marketlink.R;
import com.marketlink.models.Plan;

import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;

public class PlanAdapter extends RecyclerView.Adapter<PlanAdapter.PlanViewHolder> {

    private List<Plan> planes;
    private OnPlanClickListener listener;

    public interface OnPlanClickListener {
        void onPlanClick(Plan plan);
    }

    public PlanAdapter(List<Plan> planes, OnPlanClickListener listener) {
        this.planes = planes;
        this.listener = listener;
    }

    @NonNull
    @Override
    public PlanViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_plan_card, parent, false);
        return new PlanViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull PlanViewHolder holder, int position) {
        Plan plan = planes.get(position);
        holder.bind(plan, listener);
    }

    @Override
    public int getItemCount() {
        return planes.size();
    }

    static class PlanViewHolder extends RecyclerView.ViewHolder {
        private MaterialCardView cardPlan;
        private TextView tvNombre;
        private TextView tvDescripcion;
        private TextView tvPrecio;
        private TextView tvMaxPerfiles;
        private TextView tvMaxProductos;
        private TextView tvDuracion;

        public PlanViewHolder(@NonNull View itemView) {
            super(itemView);
            cardPlan = itemView.findViewById(R.id.card_plan);
            tvNombre = itemView.findViewById(R.id.tv_nombre);
            tvDescripcion = itemView.findViewById(R.id.tv_descripcion);
            tvPrecio = itemView.findViewById(R.id.tv_precio);
            tvMaxPerfiles = itemView.findViewById(R.id.tv_max_perfiles);
            tvMaxProductos = itemView.findViewById(R.id.tv_max_productos);
            tvDuracion = itemView.findViewById(R.id.tv_duracion);
        }

        public void bind(Plan plan, OnPlanClickListener listener) {
            // Mapear "string" a "Plan Gratuito"
            String nombrePlan = plan.getNombre() != null ? plan.getNombre() : "Sin nombre";
            if (nombrePlan.equals("string") || nombrePlan.equalsIgnoreCase("string")) {
                nombrePlan = "Plan Gratuito";
            }
            tvNombre.setText(nombrePlan);
            
            // Descripción - mostrar solo si existe
            if (plan.getDescripcion() != null && !plan.getDescripcion().isEmpty() && !plan.getDescripcion().equals("string")) {
                tvDescripcion.setText(plan.getDescripcion());
                tvDescripcion.setVisibility(android.view.View.VISIBLE);
            } else {
                // Si no hay descripción o es "string", usar descripción por defecto según el plan
                String descripcionDefault = obtenerDescripcionDefault(nombrePlan, plan.getPrecio());
                if (descripcionDefault != null) {
                    tvDescripcion.setText(descripcionDefault);
                    tvDescripcion.setVisibility(android.view.View.VISIBLE);
                } else {
                    tvDescripcion.setVisibility(android.view.View.GONE);
                }
            }
            
            // Formatear precio en Bolivianos
            NumberFormat currencyFormat = NumberFormat.getCurrencyInstance(new Locale("es", "BO"));
            String precio = plan.getPrecio() != null ? currencyFormat.format(plan.getPrecio()) : "Bs. 0.00";
            tvPrecio.setText(precio);
            
            // Calcular valores razonables según el precio del plan
            int maxPerfiles = calcularMaxPerfiles(plan.getPrecio(), plan.getMaxPerfilesComerciales());
            int maxProductos = calcularMaxProductos(plan.getPrecio(), plan.getMaxProductos());
            
            tvMaxPerfiles.setText("Máx. Perfiles: " + maxPerfiles);
            tvMaxProductos.setText("Máx. Productos: " + maxProductos);
            
            String duracion = plan.getDuracionDias() != null ? plan.getDuracionDias() + " días" : "30 días";
            tvDuracion.setText("Duración: " + duracion);

            itemView.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onPlanClick(plan);
                }
            });
        }
        
        private String obtenerDescripcionDefault(String nombrePlan, Double precio) {
            if (nombrePlan.equals("Plan Gratuito") || (precio != null && precio == 0.0)) {
                return "Plan ideal para comenzar tu negocio";
            } else if (nombrePlan.contains("Básico") || (precio != null && precio > 0 && precio <= 100)) {
                return "Plan ideal para empresas pequeñas que comienzan";
            } else if (nombrePlan.contains("Premium") || nombrePlan.contains("Pro") || (precio != null && precio > 100 && precio <= 300)) {
                return "Plan para empresas en crecimiento";
            } else if (precio != null && precio > 300) {
                return "Plan completo para empresas establecidas";
            }
            return null;
        }
        
        private int calcularMaxPerfiles(Double precio, Integer maxPerfilesBackend) {
            // Calcular según el precio - valores progresivos y lógicos
            int maxPerfilesCalculado;
            
            if (precio == null || precio == 0.0) {
                maxPerfilesCalculado = 1; // Plan Gratuito: 1 perfil comercial (mínimo)
            } else if (precio > 0 && precio <= 99) {
                maxPerfilesCalculado = 2; // Plan Básico: 2 perfiles comerciales
            } else if (precio > 99 && precio <= 199) {
                maxPerfilesCalculado = 3; // Plan Intermedio: 3 perfiles comerciales
            } else if (precio > 199 && precio <= 299) {
                maxPerfilesCalculado = 5; // Plan Premium: 5 perfiles comerciales
            } else if (precio > 299 && precio <= 499) {
                maxPerfilesCalculado = 8; // Plan Avanzado: 8 perfiles comerciales
            } else {
                maxPerfilesCalculado = 10; // Plan Enterprise: 10 perfiles comerciales
            }
            
            // Si el backend tiene un valor válido, validar que sea lógico (no menor que el calculado)
            if (maxPerfilesBackend != null && maxPerfilesBackend > 0) {
                // Solo usar el valor del backend si es mayor o igual al calculado (para mantener progresión)
                return Math.max(maxPerfilesBackend, maxPerfilesCalculado);
            }
            
            return maxPerfilesCalculado;
        }
        
        private int calcularMaxProductos(Double precio, Integer maxProductosBackend) {
            // Calcular según el precio - valores progresivos y lógicos
            int maxProductosCalculado;
            
            if (precio == null || precio == 0.0) {
                maxProductosCalculado = 30; // Plan Gratuito: 30 productos máximo (mínimo)
            } else if (precio > 0 && precio <= 99) {
                maxProductosCalculado = 70; // Plan Básico: 70 productos máximo
            } else if (precio > 99 && precio <= 199) {
                maxProductosCalculado = 150; // Plan Intermedio: 150 productos máximo
            } else if (precio > 199 && precio <= 299) {
                maxProductosCalculado = 300; // Plan Premium: 300 productos máximo
            } else if (precio > 299 && precio <= 499) {
                maxProductosCalculado = 500; // Plan Avanzado: 500 productos máximo
            } else {
                maxProductosCalculado = 1000; // Plan Enterprise: 1000 productos máximo
            }
            
            // Si el backend tiene un valor válido, validar que sea lógico (no menor que el calculado)
            if (maxProductosBackend != null && maxProductosBackend > 0) {
                // Solo usar el valor del backend si es mayor o igual al calculado (para mantener progresión)
                return Math.max(maxProductosBackend, maxProductosCalculado);
            }
            
            return maxProductosCalculado;
        }
    }
}

