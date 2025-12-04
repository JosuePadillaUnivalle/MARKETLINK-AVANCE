package com.marketlink.fragments.pedidos;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.marketlink.R;
import com.marketlink.adapters.PedidoProductoAdapter;
import com.marketlink.models.Pedido;
import com.marketlink.models.PedidoItem;
import com.marketlink.network.ApiClient;
import com.marketlink.network.ApiService;

import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class PedidoDetailFragment extends Fragment {

    private Pedido pedido;
    private TextView tvPedidoId;
    private TextView tvFecha;
    private TextView tvHora;
    private TextView tvDireccion;
    private android.view.ViewGroup llDireccion;
    private TextView tvSubtotal;
    private TextView tvTotal;
    private Chip chipStatus;
    private MaterialButton btnVerTracking;
    private RecyclerView rvProductos;
    private PedidoProductoAdapter productoAdapter;

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_pedido_detail, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        // Setup Toolbar
        Toolbar toolbar = view.findViewById(R.id.toolbar);
        if (getActivity() != null && toolbar != null) {
            ((AppCompatActivity) getActivity()).setSupportActionBar(toolbar);
            if (((AppCompatActivity) getActivity()).getSupportActionBar() != null) {
                ((AppCompatActivity) getActivity()).getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            }
            toolbar.setNavigationOnClickListener(v -> Navigation.findNavController(requireView()).navigateUp());
        }

        // Initialize views
        tvPedidoId = view.findViewById(R.id.tv_pedido_id);
        tvFecha = view.findViewById(R.id.tv_fecha);
        tvHora = view.findViewById(R.id.tv_hora);
        tvDireccion = view.findViewById(R.id.tv_direccion);
        llDireccion = view.findViewById(R.id.ll_direccion);
        tvSubtotal = view.findViewById(R.id.tv_subtotal);
        tvTotal = view.findViewById(R.id.tv_total);
        chipStatus = view.findViewById(R.id.chip_status);
        btnVerTracking = view.findViewById(R.id.btn_ver_tracking);
        rvProductos = view.findViewById(R.id.rv_productos);

        // Setup RecyclerView
        rvProductos.setLayoutManager(new LinearLayoutManager(getContext()));
        productoAdapter = new PedidoProductoAdapter(new ArrayList<>());
        rvProductos.setAdapter(productoAdapter);

        // Get pedido ID from arguments
        String pedidoId = null;
        if (getArguments() != null) {
            pedidoId = getArguments().getString("pedido_id");
        }

        if (pedidoId == null || pedidoId.isEmpty()) {
            Toast.makeText(getContext(), "Error: Pedido no encontrado", Toast.LENGTH_SHORT).show();
            Navigation.findNavController(requireView()).navigateUp();
            return;
        }

        // Load pedido data
        loadPedido(pedidoId);
    }

    private void loadPedido(String pedidoId) {
        ApiService apiService = ApiClient.getClient().create(ApiService.class);
        Call<Pedido> call = apiService.getPedido(pedidoId);

        call.enqueue(new Callback<Pedido>() {
            @Override
            public void onResponse(Call<Pedido> call, Response<Pedido> response) {
                if (response.isSuccessful() && response.body() != null) {
                    pedido = response.body();
                    displayPedidoInfo();
                } else {
                    Toast.makeText(getContext(), "Error al cargar pedido: " + response.message(), Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<Pedido> call, Throwable t) {
                Toast.makeText(getContext(), "Error de conexión: " + t.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void displayPedidoInfo() {
        if (pedido == null) return;

        // Pedido ID
        String shortId = pedido.getId() != null && pedido.getId().length() > 8 
            ? pedido.getId().substring(0, 8) 
            : pedido.getId();
        tvPedidoId.setText("Pedido #" + shortId);

        // Fecha y hora
        if (pedido.getFechaCreacion() != null) {
            try {
                SimpleDateFormat dateFormat = new SimpleDateFormat("EEEE, d 'de' MMMM 'de' yyyy", new Locale("es", "BO"));
                tvFecha.setText(dateFormat.format(pedido.getFechaCreacion()));
                
                SimpleDateFormat timeFormat = new SimpleDateFormat("hh:mm a", new Locale("es", "BO"));
                tvHora.setText(timeFormat.format(pedido.getFechaCreacion()));
            } catch (Exception e) {
                tvFecha.setText("Fecha no disponible");
                tvHora.setText("");
            }
        }

        // Dirección
        if (pedido.getDireccionEntrega() != null && !pedido.getDireccionEntrega().isEmpty()) {
            tvDireccion.setText(pedido.getDireccionEntrega());
            if (llDireccion != null) {
                llDireccion.setVisibility(View.VISIBLE);
            }
        } else {
            if (llDireccion != null) {
                llDireccion.setVisibility(View.GONE);
            }
        }

        // Precios
        NumberFormat formatter = NumberFormat.getCurrencyInstance(new Locale("es", "BO"));
        if (pedido.getSubtotal() != null) {
            tvSubtotal.setText(formatter.format(pedido.getSubtotal()));
        }
        if (pedido.getTotal() != null) {
            tvTotal.setText(formatter.format(pedido.getTotal()));
        }

        // Estado
        String estado = pedido.getEstado() != null ? pedido.getEstado() : "Pendiente";
        chipStatus.setText(estado);
        
        int chipBgColor;
        if (estado.equals("Pendiente")) {
            chipBgColor = R.color.colorWarning;
        } else if (estado.equals("Entregado")) {
            chipBgColor = R.color.colorSuccess;
        } else if (estado.equals("En Curso") || estado.equals("En Ruta") || estado.equals("EnCamino")) {
            chipBgColor = R.color.colorPrimary;
        } else {
            chipBgColor = R.color.colorOnSurface;
        }
        chipStatus.setChipBackgroundColorResource(chipBgColor);
        
        // Mostrar botón de tracking solo si el pedido está en ruta o en camino
        if (btnVerTracking != null) {
            boolean mostrarTracking = estado.equals("En Ruta") || estado.equals("EnCamino") || estado.equals("EnCurso");
            btnVerTracking.setVisibility(mostrarTracking ? View.VISIBLE : View.GONE);
            
            if (mostrarTracking) {
                btnVerTracking.setOnClickListener(v -> {
                    navegarATracking();
                });
            }
        }

        // Productos
        if (pedido.getItems() != null && !pedido.getItems().isEmpty()) {
            productoAdapter.updateList(pedido.getItems());
        } else {
            productoAdapter.updateList(new ArrayList<>());
        }
    }
    
    private void navegarATracking() {
        if (pedido == null) return;
        
        Bundle args = new Bundle();
        args.putString("pedido_id", pedido.getId());
        args.putString("pedido_perfil_id", pedido.getPerfilComercialId());
        
        // Mapear estado del backend al estado de la app
        String estadoApp = mapearEstadoABackend(pedido.getEstado());
        args.putString("pedido_status", estadoApp);
        
        // Agregar coordenadas si están disponibles
        if (pedido.getLatitudEntrega() != null && pedido.getLongitudEntrega() != null) {
            args.putDouble("pedido_lat", pedido.getLatitudEntrega());
            args.putDouble("pedido_lng", pedido.getLongitudEntrega());
        }
        
        Navigation.findNavController(requireView())
                .navigate(R.id.action_pedidoDetailFragment_to_trackingFragment, args);
    }
    
    private String mapearEstadoABackend(String estadoBackend) {
        if (estadoBackend == null) return "Pendiente";
        
        // Mapear estados del backend a estados de la app para el tracking
        switch (estadoBackend) {
            case "EnPreparacion":
                return "Preparando";
            case "Pendiente":
                return "Pendiente";
            case "EnCamino":
            case "EnCurso":
            case "En Ruta":
                return "En Ruta";
            case "Entregado":
                return "Entregado";
            default:
                return estadoBackend;
        }
    }
}

