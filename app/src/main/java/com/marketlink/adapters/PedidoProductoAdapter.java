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
import com.marketlink.models.PedidoItem;
import com.marketlink.models.Producto;
import com.marketlink.network.ApiClient;
import com.marketlink.network.ApiService;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class PedidoProductoAdapter extends RecyclerView.Adapter<PedidoProductoAdapter.ProductoViewHolder> {

    private List<PedidoItem> items;

    public PedidoProductoAdapter(List<PedidoItem> items) {
        this.items = items != null ? items : new ArrayList<>();
    }

    public void updateList(List<PedidoItem> newItems) {
        this.items = newItems != null ? newItems : new ArrayList<>();
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ProductoViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_pedido_producto, parent, false);
        return new ProductoViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ProductoViewHolder holder, int position) {
        PedidoItem item = items.get(position);
        holder.bind(item);
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ProductoViewHolder extends RecyclerView.ViewHolder {
        private TextView tvProductoNombre;
        private TextView tvCantidadPrecio;
        private TextView tvSubtotal;
        private ImageView ivProductImage;
        private ImageView ivProductIcon;

        public ProductoViewHolder(@NonNull View itemView) {
            super(itemView);
            tvProductoNombre = itemView.findViewById(R.id.tv_producto_nombre);
            tvCantidadPrecio = itemView.findViewById(R.id.tv_cantidad_precio);
            tvSubtotal = itemView.findViewById(R.id.tv_subtotal);
            ivProductImage = itemView.findViewById(R.id.iv_product_image);
            ivProductIcon = itemView.findViewById(R.id.iv_product_icon);
        }

        public void bind(PedidoItem item) {
            tvProductoNombre.setText(item.getNombreProducto() != null ? item.getNombreProducto() : "Producto sin nombre");
            
            // Cantidad y precio unitario
            int cantidad = item.getCantidad() != null ? item.getCantidad() : 0;
            NumberFormat formatter = NumberFormat.getCurrencyInstance(new Locale("es", "BO"));
            String precioUnitario = item.getPrecioUnitario() != null 
                ? formatter.format(item.getPrecioUnitario()) 
                : "Bs. 0.00";
            tvCantidadPrecio.setText("Cantidad: " + cantidad + " x " + precioUnitario);
            
            // Subtotal
            if (item.getSubtotal() != null) {
                tvSubtotal.setText(formatter.format(item.getSubtotal()));
            } else {
                tvSubtotal.setText("Bs. 0.00");
            }

            // Load product image
            loadProductImage(item.getProductoId());
        }

        private void loadProductImage(String productoId) {
            if (productoId == null || productoId.isEmpty()) {
                // Show placeholder if no product ID
                ivProductImage.setVisibility(View.GONE);
                ivProductIcon.setVisibility(View.VISIBLE);
                return;
            }

            ApiService apiService = ApiClient.getClient().create(ApiService.class);
            Call<Producto> call = apiService.getProducto(productoId);

            call.enqueue(new Callback<Producto>() {
                @Override
                public void onResponse(Call<Producto> call, Response<Producto> response) {
                    if (response.isSuccessful() && response.body() != null) {
                        Producto producto = response.body();
                        String imagenUrl = producto.getImagenUrl();

                        if (imagenUrl != null && !imagenUrl.isEmpty()) {
                            // Show product image
                            ivProductIcon.setVisibility(View.GONE);
                            ivProductImage.setVisibility(View.VISIBLE);
                            Glide.with(itemView.getContext())
                                    .load(imagenUrl)
                                    .placeholder(R.drawable.ic_package_2)
                                    .error(R.drawable.ic_package_2)
                                    .centerCrop()
                                    .into(ivProductImage);
                        } else {
                            // Show placeholder icon
                            ivProductImage.setVisibility(View.GONE);
                            ivProductIcon.setVisibility(View.VISIBLE);
                        }
                    } else {
                        // Show placeholder on error
                        ivProductImage.setVisibility(View.GONE);
                        ivProductIcon.setVisibility(View.VISIBLE);
                    }
                }

                @Override
                public void onFailure(Call<Producto> call, Throwable t) {
                    // Show placeholder on failure
                    ivProductImage.setVisibility(View.GONE);
                    ivProductIcon.setVisibility(View.VISIBLE);
                }
            });
        }
    }
}

