package com.marketlink.fragments.productos;

import android.content.Context;
import android.content.SharedPreferences;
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
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;

import com.bumptech.glide.Glide;
import com.google.android.material.button.MaterialButton;
import com.marketlink.R;
import com.marketlink.models.Categoria;
import com.marketlink.models.Producto;
import com.marketlink.network.ApiClient;
import com.marketlink.network.ApiService;
import com.marketlink.utils.CartManager;

import java.text.NumberFormat;
import java.util.Locale;

import android.widget.ImageView;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class ProductDetailFragment extends Fragment {

    private Producto producto;
    private Categoria categoria;

    // Views
    private ImageView ivProductImage;
    private TextView tvProductName;
    private TextView tvProductPrice;
    private TextView tvProductDescription;
    private TextView tvCategory;
    private TextView tvStock;
    private MaterialButton btnAddToCart;
    private MaterialButton btnVerEmpresa;
    private String tipoUsuario;

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_product_detail, container, false);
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
        ivProductImage = view.findViewById(R.id.iv_product_image);
        tvProductName = view.findViewById(R.id.tv_product_name);
        tvProductPrice = view.findViewById(R.id.tv_product_price);
        tvProductDescription = view.findViewById(R.id.tv_product_description);
        tvCategory = view.findViewById(R.id.tv_category);
        tvStock = view.findViewById(R.id.tv_stock);
        btnAddToCart = view.findViewById(R.id.btn_add_to_cart);
        btnVerEmpresa = view.findViewById(R.id.btn_ver_empresa);

        // Get user type
        SharedPreferences prefs = requireActivity().getSharedPreferences("app_prefs", Context.MODE_PRIVATE);
        tipoUsuario = prefs.getString("user_tipo", "Cliente");

        // Get product ID from arguments
        String productId = null;
        if (getArguments() != null) {
            productId = getArguments().getString("producto_id");
        }

        if (productId == null || productId.isEmpty()) {
            Toast.makeText(getContext(), "Error: Producto no encontrado", Toast.LENGTH_SHORT).show();
            Navigation.findNavController(requireView()).navigateUp();
            return;
        }

        // Setup Ver Empresa button
        btnVerEmpresa.setOnClickListener(v -> {
            if (producto != null && producto.getPerfilComercialId() != null) {
                Bundle args = new Bundle();
                args.putString("perfil_id", producto.getPerfilComercialId());
                Navigation.findNavController(requireView())
                    .navigate(R.id.action_productDetailFragment_to_empresaDetailFragment, args);
            } else {
                Toast.makeText(getContext(), "Información de empresa no disponible", Toast.LENGTH_SHORT).show();
            }
        });

        // Load product data
        loadProducto(productId);

        // Setup add to cart button
        if ("Cliente".equals(tipoUsuario)) {
            btnAddToCart.setVisibility(View.VISIBLE);
            btnAddToCart.setOnClickListener(v -> {
                if (producto != null) {
                    CartManager.getInstance().addItem(producto, 1);
                    Toast.makeText(getContext(), "Agregado al carrito: " + producto.getNombre(), Toast.LENGTH_SHORT).show();
                    
                    // Update badge in MainActivity
                    if (getActivity() instanceof com.marketlink.MainActivity) {
                        ((com.marketlink.MainActivity) getActivity()).actualizarBadgeCarrito();
                    }
                }
            });
        } else {
            btnAddToCart.setVisibility(View.GONE);
        }
    }

    private void loadProducto(String productId) {
        ApiService apiService = ApiClient.getClient().create(ApiService.class);
        Call<Producto> call = apiService.getProducto(productId);

        call.enqueue(new Callback<Producto>() {
            @Override
            public void onResponse(Call<Producto> call, Response<Producto> response) {
                if (response.isSuccessful() && response.body() != null) {
                    producto = response.body();
                    displayProductInfo();
                    
                    // Load category
                    if (producto.getCategoriaId() != null) {
                        loadCategoria(producto.getCategoriaId());
                    }
                    
                    // Habilitar botón Ver Empresa si hay perfil comercial
                    if (producto.getPerfilComercialId() != null) {
                        btnVerEmpresa.setEnabled(true);
                    } else {
                        btnVerEmpresa.setEnabled(false);
                    }
                } else {
                    Toast.makeText(getContext(), "Error al cargar producto: " + response.message(), Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<Producto> call, Throwable t) {
                Toast.makeText(getContext(), "Error de conexión: " + t.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void loadCategoria(String categoriaId) {
        ApiService apiService = ApiClient.getClient().create(ApiService.class);
        Call<Categoria> call = apiService.getCategoria(categoriaId);

        call.enqueue(new Callback<Categoria>() {
            @Override
            public void onResponse(Call<Categoria> call, Response<Categoria> response) {
                if (response.isSuccessful() && response.body() != null) {
                    categoria = response.body();
                    tvCategory.setText(categoria.getNombre());
                }
            }

            @Override
            public void onFailure(Call<Categoria> call, Throwable t) {
                // Silently fail, category is optional
            }
        });
    }


    private void displayProductInfo() {
        if (producto == null) return;

        tvProductName.setText(producto.getNombre() != null ? producto.getNombre() : "Sin nombre");
        
        if (producto.getPrecio() != null) {
            NumberFormat formatter = NumberFormat.getCurrencyInstance(new Locale("es", "BO"));
            tvProductPrice.setText(formatter.format(producto.getPrecio()));
        } else {
            tvProductPrice.setText("Bs. 0.00");
        }

        tvProductDescription.setText(producto.getDescripcion() != null ? producto.getDescripcion() : "Sin descripción");
        
        if (producto.getStock() != null) {
            tvStock.setText(String.valueOf(producto.getStock()));
        } else {
            tvStock.setText("0");
        }

        // Load product image
        if (producto.getImagenUrl() != null && !producto.getImagenUrl().isEmpty()) {
            Glide.with(this)
                    .load(producto.getImagenUrl())
                    .placeholder(R.drawable.ic_package_2)
                    .error(R.drawable.ic_package_2)
                    .into(ivProductImage);
        } else {
            ivProductImage.setImageResource(R.drawable.ic_package_2);
        }
    }


}

