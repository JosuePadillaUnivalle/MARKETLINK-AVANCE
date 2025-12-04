package com.marketlink.fragments.cart;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.google.android.gms.maps.model.LatLng;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.marketlink.R;
import com.marketlink.adapters.CartAdapter;
import com.marketlink.models.CartItem;
import com.marketlink.models.Pedido;
import com.marketlink.models.PedidoItem;
import com.marketlink.network.ApiClient;
import com.marketlink.network.ApiService;
import com.marketlink.utils.CartManager;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class CartFragment extends Fragment {

    private RecyclerView rvCartItems;
    private CartAdapter cartAdapter;
    private LinearLayout llEmptyCart;
    private MaterialCardView cardSummary;
    private MaterialCardView cardLocation;
    private TextView tvTotal;
    private TextView tvDeliveryLocation;
    private MaterialButton btnCheckout;
    private MaterialButton btnAgregarProductos;
    private List<CartItem> cartItems = new ArrayList<>();
    
    // Ubicación de entrega
    private LatLng deliveryLocation;
    private String deliveryAddress;

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_cart, container, false);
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

        rvCartItems = view.findViewById(R.id.rv_cart_items);
        llEmptyCart = view.findViewById(R.id.ll_empty_cart);
        cardSummary = view.findViewById(R.id.card_summary);
        cardLocation = view.findViewById(R.id.card_location);
        tvTotal = view.findViewById(R.id.tv_total);
        tvDeliveryLocation = view.findViewById(R.id.tv_delivery_location);
        btnCheckout = view.findViewById(R.id.btn_checkout);
        btnAgregarProductos = view.findViewById(R.id.btn_agregar_productos);

        rvCartItems.setLayoutManager(new LinearLayoutManager(getContext()));

        cartAdapter = new CartAdapter(cartItems, new CartAdapter.OnCartItemListener() {
            @Override
            public void onQuantityChanged() {
                updateCart();
            }

            @Override
            public void onItemRemoved() {
                updateCart();
            }
        });

        rvCartItems.setAdapter(cartAdapter);

        // Setup location selection
        if (cardLocation != null) {
            cardLocation.setOnClickListener(v -> {
                android.util.Log.d("CartFragment", "Card de ubicación clickeado");
                abrirDialogoSeleccionUbicacion();
            });
        } else {
            android.util.Log.e("CartFragment", "cardLocation es null!");
        }

        btnCheckout.setOnClickListener(v -> {
            if (cartItems.isEmpty()) {
                Toast.makeText(getContext(), "El carrito está vacío", Toast.LENGTH_SHORT).show();
                return;
            }
            if (deliveryLocation == null) {
                Toast.makeText(getContext(), "Por favor selecciona una ubicación de entrega", Toast.LENGTH_SHORT).show();
                abrirDialogoSeleccionUbicacion();
                return;
            }
            crearPedido();
        });

        btnAgregarProductos.setOnClickListener(v -> {
            // Navegar a la pantalla de inicio donde se pueden ver productos
            Navigation.findNavController(requireView())
                    .navigate(R.id.action_cartFragment_to_homeFragment);
        });

        updateCart();
    }
    
    @Override
    public void onResume() {
        super.onResume();
        // Actualizar carrito cuando el fragment vuelve a ser visible
        updateCart();
        
        // Actualizar badge en MainActivity
        if (getActivity() instanceof com.marketlink.MainActivity) {
            ((com.marketlink.MainActivity) getActivity()).actualizarBadgeCarrito();
        }
    }

    private void updateCart() {
        cartItems = CartManager.getInstance().getCartItems();
        
        if (cartItems.isEmpty()) {
            rvCartItems.setVisibility(View.GONE);
            llEmptyCart.setVisibility(View.VISIBLE);
            cardSummary.setVisibility(View.GONE);
            btnCheckout.setEnabled(false);
        } else {
            rvCartItems.setVisibility(View.VISIBLE);
            llEmptyCart.setVisibility(View.GONE);
            cardSummary.setVisibility(View.VISIBLE);
            btnCheckout.setEnabled(true);
            
            cartAdapter.updateList(cartItems);
            
            // Actualizar total
            double total = CartManager.getInstance().getTotal();
            NumberFormat formatter = NumberFormat.getCurrencyInstance(new Locale("es", "BO"));
            tvTotal.setText(formatter.format(total));
        }
    }

    private void crearPedido() {
        SharedPreferences prefs = requireActivity().getSharedPreferences("app_prefs", Context.MODE_PRIVATE);
        String token = prefs.getString("auth_token", null);
        
        if (token == null || token.isEmpty()) {
            Toast.makeText(getContext(), "Debe iniciar sesión", Toast.LENGTH_SHORT).show();
            return;
        }

        // Agrupar productos por perfil comercial
        java.util.Map<String, List<CartItem>> productosPorPerfil = new java.util.HashMap<>();
        
        for (CartItem item : cartItems) {
            String perfilId = item.getProducto().getPerfilComercialId();
            if (perfilId != null && !perfilId.isEmpty()) {
                productosPorPerfil.computeIfAbsent(perfilId, k -> new ArrayList<>()).add(item);
            }
        }

        // Crear un pedido por cada perfil comercial
        final int[] pedidosCreados = {0}; // Usar array para poder modificar desde clase interna
        final int totalPedidos = productosPorPerfil.size();
        final Pedido[] ultimoPedidoCreado = {null}; // Guardar el último pedido creado para navegar
        
        for (java.util.Map.Entry<String, List<CartItem>> entry : productosPorPerfil.entrySet()) {
            String perfilId = entry.getKey();
            List<CartItem> items = entry.getValue();
            
            Pedido pedido = new Pedido();
            pedido.setPerfilComercialId(perfilId);
            pedido.setEstado("Pendiente");
            
            // Agregar ubicación de entrega
            if (deliveryLocation != null) {
                pedido.setLatitudEntrega(deliveryLocation.latitude);
                pedido.setLongitudEntrega(deliveryLocation.longitude);
                if (deliveryAddress != null) {
                    pedido.setDireccionEntrega(deliveryAddress);
                }
            }
            
            // Crear items del pedido
            List<PedidoItem> pedidoItems = new ArrayList<>();
            double subtotal = 0.0;
            
            for (CartItem cartItem : items) {
                PedidoItem pedidoItem = new PedidoItem();
                pedidoItem.setProductoId(cartItem.getProducto().getId());
                pedidoItem.setNombreProducto(cartItem.getProducto().getNombre());
                pedidoItem.setCantidad(cartItem.getCantidad());
                pedidoItem.setPrecioUnitario(cartItem.getProducto().getPrecio());
                pedidoItem.setSubtotal(cartItem.getSubtotal());
                
                pedidoItems.add(pedidoItem);
                subtotal += cartItem.getSubtotal();
            }
            
            pedido.setItems(pedidoItems);
            pedido.setSubtotal(subtotal);
            pedido.setTotal(subtotal);
            
            // Crear pedido en el backend
            ApiService apiService = ApiClient.getClient().create(ApiService.class);
            Call<Pedido> call = apiService.createPedido(pedido);
            
            call.enqueue(new Callback<Pedido>() {
                @Override
                public void onResponse(Call<Pedido> call, Response<Pedido> response) {
                    if (response.isSuccessful()) {
                        Pedido pedidoCreado = response.body();
                        if (pedidoCreado != null) {
                            ultimoPedidoCreado[0] = pedidoCreado; // Guardar el último pedido
                        }
                        pedidosCreados[0]++;
                        
                        // Solo navegar cuando todos los pedidos estén creados
                        if (pedidosCreados[0] >= totalPedidos) {
                            // Ejecutar en el hilo principal
                            if (getActivity() != null) {
                                getActivity().runOnUiThread(() -> {
                                    // Todos los pedidos creados
                                    CartManager.getInstance().clear();
                                    
                                    // Verificar que el fragment esté adjunto antes de navegar
                                    if (!isAdded() || getActivity() == null || getView() == null) {
                                        return;
                                    }
                                    
                                    Toast.makeText(getContext(), "Pedido(s) creado(s) exitosamente", Toast.LENGTH_SHORT).show();
                                    
                                    // Navegar al tracking del último pedido creado
                                    if (ultimoPedidoCreado[0] != null) {
                                        try {
                                            Bundle args = new Bundle();
                                            args.putString("pedido_id", ultimoPedidoCreado[0].getId());
                                            args.putString("pedido_perfil_id", ultimoPedidoCreado[0].getPerfilComercialId());
                                            args.putString("pedido_status", "Preparando"); // Estado inicial para simulación
                                            // Pasar ubicación si está disponible
                                            if (deliveryLocation != null) {
                                                args.putDouble("pedido_lat", deliveryLocation.latitude);
                                                args.putDouble("pedido_lng", deliveryLocation.longitude);
                                            }
                                            
                                            // Verificar que estamos en el fragment correcto antes de navegar
                                            View view = getView();
                                            if (view != null) {
                                                androidx.navigation.NavController navController = Navigation.findNavController(view);
                                                // Verificar que la acción existe desde el destino actual
                                                if (navController.getCurrentDestination() != null && 
                                                    navController.getCurrentDestination().getId() == R.id.cartFragment) {
                                                    navController.navigate(R.id.action_cartFragment_to_trackingFragment, args);
                                                } else {
                                                    android.util.Log.w("CartFragment", "No se puede navegar: destino actual no es cartFragment");
                                                    navController.navigateUp();
                                                }
                                            }
                                        } catch (Exception e) {
                                            android.util.Log.e("CartFragment", "Error al navegar al tracking: " + e.getMessage(), e);
                                            // Si falla la navegación, solo volver atrás
                                            if (isAdded() && getView() != null) {
                                                try {
                                                    Navigation.findNavController(requireView()).navigateUp();
                                                } catch (Exception ex) {
                                                    android.util.Log.e("CartFragment", "Error al volver atrás: " + ex.getMessage());
                                                }
                                            }
                                        }
                                    } else {
                                        // Si no hay pedido creado, volver atrás
                                        if (isAdded() && getView() != null) {
                                            try {
                                                Navigation.findNavController(requireView()).navigateUp();
                                            } catch (Exception e) {
                                                android.util.Log.e("CartFragment", "Error al volver atrás: " + e.getMessage());
                                            }
                                        }
                                    }
                                });
                            }
                        }
                    } else {
                        String errorMessage = "Error al crear pedido";
                        try {
                            if (response.errorBody() != null) {
                                String errorBody = response.errorBody().string();
                                if (errorBody.contains("message")) {
                                    int messageIndex = errorBody.indexOf("\"message\"");
                                    if (messageIndex != -1) {
                                        int start = errorBody.indexOf("\"", messageIndex + 10) + 1;
                                        int end = errorBody.indexOf("\"", start);
                                        if (end > start) {
                                            errorMessage = errorBody.substring(start, end);
                                        }
                                    }
                                }
                            }
                        } catch (Exception e) {
                            errorMessage = response.message() != null ? response.message() : "Error desconocido";
                        }
                        Toast.makeText(getContext(), errorMessage, Toast.LENGTH_LONG).show();
                    }
                }

                @Override
                public void onFailure(Call<Pedido> call, Throwable t) {
                    Toast.makeText(getContext(), "Error de conexión: " + t.getMessage(), Toast.LENGTH_SHORT).show();
                }
            });
        }
    }
    
    private void abrirDialogoSeleccionUbicacion() {
        if (getActivity() == null || !isAdded()) {
            return;
        }
        
        try {
            SelectLocationDialogFragment dialog = SelectLocationDialogFragment.newInstance();
            dialog.setOnLocationSelectedListener(new SelectLocationDialogFragment.OnLocationSelectedListener() {
                @Override
                public void onLocationSelected(LatLng location, String address) {
                    deliveryLocation = location;
                    deliveryAddress = address;
                    if (tvDeliveryLocation != null) {
                        tvDeliveryLocation.setText(address);
                    }
                }
            });
            dialog.show(requireActivity().getSupportFragmentManager(), "SelectLocationDialog");
        } catch (Exception e) {
            Toast.makeText(getContext(), "Error al abrir el mapa: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            android.util.Log.e("CartFragment", "Error al abrir diálogo de ubicación", e);
        }
    }
}

