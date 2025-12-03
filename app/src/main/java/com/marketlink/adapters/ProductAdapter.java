package com.marketlink.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.marketlink.R;
import com.marketlink.models.Producto;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class ProductAdapter extends RecyclerView.Adapter<ProductAdapter.ProductViewHolder> {

    private List<Producto> products;
    private java.util.Map<String, String> perfilesMap; // Map de perfilId -> nombre
    private OnProductClickListener listener;
    private boolean showAddToCartButton; // Controlar visibilidad del botón
    private boolean isSearchMode; // Modo búsqueda: solo nombre, precio y stock

    public interface OnProductClickListener {
        void onProductClick(Producto producto);
        void onAddToCartClick(Producto producto);
        void onEmpresaClick(String perfilComercialId); // Nuevo: click en nombre de empresa
    }

    public ProductAdapter(List<Producto> products, OnProductClickListener listener) {
        this.products = products != null ? products : new ArrayList<>();
        this.perfilesMap = new java.util.HashMap<>();
        this.listener = listener;
        this.showAddToCartButton = true; // Por defecto visible
        this.isSearchMode = false; // Por defecto no es modo búsqueda
    }
    
    public void setSearchMode(boolean searchMode) {
        this.isSearchMode = searchMode;
        notifyDataSetChanged();
    }

    public void setShowAddToCartButton(boolean show) {
        this.showAddToCartButton = show;
        notifyDataSetChanged();
    }

    public void updateList(List<Producto> newProducts) {
        this.products = newProducts != null ? newProducts : new ArrayList<>();
        notifyDataSetChanged();
    }

    public void setPerfilesMap(java.util.Map<String, String> perfilesMap) {
        this.perfilesMap = perfilesMap != null ? perfilesMap : new java.util.HashMap<>();
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ProductViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        int layoutId = isSearchMode ? R.layout.item_product_search : R.layout.item_product_card;
        View view = LayoutInflater.from(parent.getContext())
                .inflate(layoutId, parent, false);
        return new ProductViewHolder(view, isSearchMode);
    }

    @Override
    public void onBindViewHolder(@NonNull ProductViewHolder holder, int position) {
        Producto producto = products.get(position);
        String empresaNombre = null;
        if (producto.getPerfilComercialId() != null && perfilesMap != null) {
            empresaNombre = perfilesMap.get(producto.getPerfilComercialId());
        }
        holder.bind(producto, empresaNombre, listener, showAddToCartButton);
    }

    @Override
    public int getItemCount() {
        return products.size();
    }

    static class ProductViewHolder extends RecyclerView.ViewHolder {
        private ImageView ivProductImage;
        private ImageView ivPlaceholderIcon;
        private TextView tvProductName;
        private TextView tvEmpresaName;
        private TextView tvProductPrice;
        private TextView tvProductStock; // Para modo búsqueda y modo normal
        private com.google.android.material.button.MaterialButton btnAddCart;
        private boolean isSearchMode;

        public ProductViewHolder(@NonNull View itemView, boolean isSearchMode) {
            super(itemView);
            this.isSearchMode = isSearchMode;
            tvProductName = itemView.findViewById(R.id.tv_product_name);
            tvProductPrice = itemView.findViewById(R.id.tv_product_price);
            
            // La imagen está en ambos layouts
            ivProductImage = itemView.findViewById(R.id.iv_product_image);
            ivPlaceholderIcon = itemView.findViewById(R.id.iv_placeholder_icon);
            
            if (isSearchMode) {
                // Modo búsqueda: nombre, precio, stock e imagen
                tvProductStock = itemView.findViewById(R.id.tv_product_stock);
            } else {
                // Modo normal: todos los elementos
                tvEmpresaName = itemView.findViewById(R.id.tv_empresa_name);
                tvProductStock = itemView.findViewById(R.id.tv_product_stock); // Stock también en modo normal
                btnAddCart = itemView.findViewById(R.id.btn_add_cart);
            }
        }

        public void bind(Producto producto, String empresaNombre, OnProductClickListener listener, boolean showAddToCart) {
            if (producto == null) return;
            
            // Validar que las vistas existan
            if (tvProductName == null || tvProductPrice == null) return;
            
            tvProductName.setText(producto.getNombre() != null ? producto.getNombre() : "Sin nombre");
            
            // Format price
            try {
                if (producto.getPrecio() != null) {
                    NumberFormat formatter = NumberFormat.getCurrencyInstance(new Locale("es", "BO"));
                    tvProductPrice.setText(formatter.format(producto.getPrecio()));
                } else {
                    tvProductPrice.setText("Bs. 0.00");
                }
            } catch (Exception e) {
                tvProductPrice.setText("Bs. 0.00");
            }
            
            // Handle image (disponible en ambos modos)
            if (ivProductImage != null && ivPlaceholderIcon != null && itemView.getContext() != null) {
                try {
                    if (producto.getImagenUrl() != null && !producto.getImagenUrl().isEmpty()) {
                        ivProductImage.setVisibility(View.VISIBLE);
                        ivPlaceholderIcon.setVisibility(View.GONE);
                        Glide.with(itemView.getContext())
                                .load(producto.getImagenUrl())
                                .placeholder(R.drawable.ic_package_2)
                                .error(R.drawable.ic_package_2)
                                .thumbnail(0.1f) // Optimización: mostrar thumbnail primero
                                .into(ivProductImage);
                    } else {
                        // Use placeholder
                        ivProductImage.setVisibility(View.GONE);
                        ivPlaceholderIcon.setVisibility(View.VISIBLE);
                        ivPlaceholderIcon.setImageResource(R.drawable.ic_package_2);
                    }
                } catch (Exception e) {
                    // Si hay error, mostrar placeholder
                    if (ivProductImage != null) ivProductImage.setVisibility(View.GONE);
                    if (ivPlaceholderIcon != null) {
                        ivPlaceholderIcon.setVisibility(View.VISIBLE);
                        ivPlaceholderIcon.setImageResource(R.drawable.ic_package_2);
                    }
                }
            }
            
            // Mostrar stock (en ambos modos)
            if (tvProductStock != null) {
                try {
                    int stock = producto.getStock() != null ? producto.getStock() : 0;
                    tvProductStock.setText("Stock: " + stock);
                    tvProductStock.setVisibility(View.VISIBLE);
                } catch (Exception e) {
                    // Si hay error, ocultar el stock
                    tvProductStock.setVisibility(View.GONE);
                }
            }

            if (isSearchMode) {
                // Modo búsqueda: solo stock ya está mostrado arriba
            } else {
                // Modo normal: mostrar todos los elementos
                // Mostrar nombre de empresa/perfil comercial (clickeable)
                if (tvEmpresaName != null) {
                    if (empresaNombre != null && !empresaNombre.isEmpty() && producto.getPerfilComercialId() != null) {
                        tvEmpresaName.setVisibility(View.VISIBLE);
                        tvEmpresaName.setText(empresaNombre);
                        tvEmpresaName.setTextColor(itemView.getContext().getResources().getColor(R.color.colorPrimary, null));
                        tvEmpresaName.setClickable(true);
                        tvEmpresaName.setFocusable(true);
                        tvEmpresaName.setOnClickListener(v -> {
                            if (listener != null) {
                                listener.onEmpresaClick(producto.getPerfilComercialId());
                            }
                        });
                    } else {
                        tvEmpresaName.setVisibility(View.GONE);
                    }
                }

                // Mostrar/ocultar botón según configuración
                if (btnAddCart != null) {
                    if (showAddToCart) {
                        btnAddCart.setVisibility(View.VISIBLE);
                        btnAddCart.setOnClickListener(v -> {
                            if (listener != null) {
                                listener.onAddToCartClick(producto);
                            }
                        });
                    } else {
                        btnAddCart.setVisibility(View.GONE);
                    }
                }
            }

            itemView.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onProductClick(producto);
                }
            });
        }
    }
}
