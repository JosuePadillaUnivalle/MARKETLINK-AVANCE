package com.marketlink.fragments.home;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ProgressBar;
import android.widget.Toast;

import androidx.appcompat.widget.SearchView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.view.GravityCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;
import androidx.navigation.ui.AppBarConfiguration;
import androidx.navigation.ui.NavigationUI;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.marketlink.MainActivity;
import com.marketlink.R;
import com.marketlink.adapters.CategoriaAdapter;
import com.marketlink.adapters.PerfilComercialAdapter;
import com.marketlink.adapters.ProductAdapter;
import com.marketlink.models.Categoria;
import com.marketlink.models.Cliente;
import com.marketlink.models.PerfilComercial;
import com.marketlink.models.Producto;
import com.marketlink.network.ApiClient;
import com.marketlink.network.ApiService;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class HomeFragment extends Fragment {

    private RecyclerView rvCategorias;
    private RecyclerView rvEmpresas;
    private RecyclerView rvProductosBusqueda;
    private android.widget.TextView tvResultadosBusqueda;
    private android.widget.FrameLayout flResultadosBusqueda;
    private android.widget.TextView tvEmpresasTitle;
    private androidx.appcompat.widget.SearchView searchView;
    private ProgressBar progressBar;
    private String ciudadId;
    private String categoriaSeleccionadaId = null; // Para rastrear categoría seleccionada
    private List<Categoria> categorias = new ArrayList<>();
    private List<PerfilComercial> perfilesComerciales = new ArrayList<>(); // Todas las empresas
    private List<PerfilComercial> perfilesPorCategoria = new ArrayList<>(); // Empresas filtradas por categoría
    private List<PerfilComercial> perfilesFiltrados = new ArrayList<>(); // Empresas mostradas (puede incluir búsqueda)
    private List<Producto> todosProductos = new ArrayList<>(); // Todos los productos para búsqueda
    private List<Producto> productosBusqueda = new ArrayList<>(); // Productos encontrados en búsqueda
    private java.util.Map<String, String> perfilesMap = new java.util.HashMap<>(); // Map perfilId -> nombre
    private CategoriaAdapter categoriaAdapter;
    private PerfilComercialAdapter perfilAdapter;
    private ProductAdapter productAdapter;
    private android.os.Handler searchHandler = new android.os.Handler(android.os.Looper.getMainLooper());
    private Runnable searchRunnable;

    public HomeFragment() {
        // Required empty public constructor
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_home, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        // Setup Toolbar
        Toolbar toolbar = view.findViewById(R.id.toolbar);
        if (getActivity() != null && toolbar != null) {
            ((AppCompatActivity) getActivity()).setSupportActionBar(toolbar);

            DrawerLayout drawerLayout = ((MainActivity) getActivity()).getDrawerLayout();

            if (drawerLayout != null) {
                AppBarConfiguration appBarConfiguration = new AppBarConfiguration.Builder(
                        R.id.homeFragment, R.id.pedidosListFragment, R.id.productCatalogFragment)
                        .setOpenableLayout(drawerLayout).build();

                NavigationUI.setupWithNavController(toolbar, Navigation.findNavController(view), appBarConfiguration);
            }
        }

        rvCategorias = view.findViewById(R.id.rv_categorias);
        rvEmpresas = view.findViewById(R.id.rv_empresas);
        rvProductosBusqueda = view.findViewById(R.id.rv_productos_busqueda);
        tvResultadosBusqueda = view.findViewById(R.id.tv_resultados_busqueda);
        flResultadosBusqueda = view.findViewById(R.id.fl_resultados_busqueda);
        tvEmpresasTitle = view.findViewById(R.id.tv_empresas_title);
        searchView = view.findViewById(R.id.search_view);
        progressBar = view.findViewById(R.id.progress_bar);

        // Setup RecyclerViews
        rvCategorias.setLayoutManager(new LinearLayoutManager(getContext(), LinearLayoutManager.HORIZONTAL, false));
        rvEmpresas.setLayoutManager(new LinearLayoutManager(getContext()));
        
        // Configurar GridLayoutManager para productos de búsqueda
        GridLayoutManager gridLayoutManager = new GridLayoutManager(getContext(), 2);
        rvProductosBusqueda.setLayoutManager(gridLayoutManager);
        rvProductosBusqueda.setHasFixedSize(false);
        rvProductosBusqueda.setNestedScrollingEnabled(false); // Importante cuando está dentro de ScrollView

        // Inicializar adaptadores vacíos desde el principio
        categoriaAdapter = new CategoriaAdapter(new ArrayList<>(), categoria -> {
            // Al seleccionar categoría, filtrar empresas que tengan productos en esa categoría
            categoriaSeleccionadaId = categoria.getId();
            filtrarEmpresasPorCategoria(categoria.getId());
            // Limpiar búsqueda cuando se selecciona categoría
            searchView.setQuery("", false);
        });
        rvCategorias.setAdapter(categoriaAdapter);

        perfilAdapter = new PerfilComercialAdapter(new ArrayList<>(), perfil -> {
            Bundle args = new Bundle();
            args.putString("perfil_id", perfil.getId());
            Navigation.findNavController(requireView())
                .navigate(R.id.action_homeFragment_to_empresaDetailFragment, args);
        });
        rvEmpresas.setAdapter(perfilAdapter);

        // Cargar categorías primero (no dependen de la ciudad)
        cargarCategorias();

        // Obtener ciudad del cliente y luego cargar empresas
        obtenerCiudadCliente();

        // Asegurar que no haya sombras (ya usamos LinearLayout en lugar de CardView)
        
        // Personalizar estilo del SearchView para que se vea más profesional
        try {
            // Personalizar el icono de búsqueda
            int searchIconId = getResources().getIdentifier("android:id/search_mag_icon", null, null);
            if (searchIconId != 0) {
                android.widget.ImageView searchIcon = searchView.findViewById(searchIconId);
                if (searchIcon != null) {
                    searchIcon.setImageResource(R.drawable.ic_search);
                    searchIcon.setColorFilter(getResources().getColor(R.color.colorPrimary, null));
                }
            }
            
            // Personalizar el EditText del SearchView
            int searchEditTextId = getResources().getIdentifier("android:id/search_src_text", null, null);
            if (searchEditTextId != 0) {
                android.widget.EditText searchEditText = searchView.findViewById(searchEditTextId);
                if (searchEditText != null) {
                    searchEditText.setTextColor(getResources().getColor(R.color.colorTextPrimary, null));
                    searchEditText.setHintTextColor(getResources().getColor(R.color.colorTextSecondary, null));
                    searchEditText.setTextSize(16);
                    searchEditText.setTypeface(android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.NORMAL));
                    // Eliminar elevación del EditText interno
                    searchEditText.setElevation(0f);
                    searchEditText.setStateListAnimator(null);
                    searchEditText.setOutlineProvider(null);
                }
            }
            
            // Eliminar elevación de todos los componentes internos del SearchView
            searchView.setElevation(0f);
            searchView.setStateListAnimator(null);
            
            // Buscar y eliminar elevación de cualquier ViewGroup interno
            android.view.ViewGroup searchViewGroup = (android.view.ViewGroup) searchView;
            for (int i = 0; i < searchViewGroup.getChildCount(); i++) {
                android.view.View child = searchViewGroup.getChildAt(i);
                child.setElevation(0f);
                child.setStateListAnimator(null);
                if (child instanceof android.view.ViewGroup) {
                    removeElevationFromViewGroup((android.view.ViewGroup) child);
                }
            }
            
            // Personalizar el botón de cerrar (X)
            int closeButtonId = getResources().getIdentifier("android:id/search_close_btn", null, null);
            if (closeButtonId != 0) {
                android.widget.ImageView closeButton = searchView.findViewById(closeButtonId);
                if (closeButton != null) {
                    closeButton.setColorFilter(getResources().getColor(R.color.colorTextSecondary, null));
                }
            }
        } catch (Exception e) {
            android.util.Log.e("HomeFragment", "Error al personalizar SearchView: " + e.getMessage());
        }
        
        // Setup SearchView - Buscar por productos
        searchView.setOnQueryTextListener(new SearchView.OnQueryTextListener() {
            @Override
            public boolean onQueryTextSubmit(String query) {
                // Cancelar búsqueda pendiente
                if (searchRunnable != null) {
                    searchHandler.removeCallbacks(searchRunnable);
                }
                if (query != null && !query.trim().isEmpty()) {
                    buscarProductos(query.trim(), false);
                } else {
                    ocultarResultadosBusqueda();
                }
                return true;
            }

            @Override
            public boolean onQueryTextChange(String newText) {
                // Cancelar búsqueda anterior pendiente
                if (searchRunnable != null) {
                    searchHandler.removeCallbacks(searchRunnable);
                }
                
                if (newText == null || newText.trim().isEmpty()) {
                    ocultarResultadosBusqueda();
                } else {
                    // Agregar delay para evitar búsquedas en cada tecla (debounce)
                    final String query = newText.trim();
                    searchRunnable = () -> buscarProductos(query, true);
                    searchHandler.postDelayed(searchRunnable, 500); // 500ms de delay
                }
                return true;
            }
        });
        
        // Cargar todos los productos y perfiles para búsqueda
        cargarProductosParaBusqueda();
        cargarPerfilesParaMapa();
    }
    
    @Override
    public void onResume() {
        super.onResume();
        // Recargar productos si la lista está vacía (por si se perdió al navegar)
        if (todosProductos.isEmpty()) {
            cargarProductosParaBusqueda();
        } else {
            // Si ya hay productos cargados y hay texto en el SearchView, ejecutar búsqueda silenciosamente
            if (searchView != null) {
                String query = searchView.getQuery() != null ? searchView.getQuery().toString() : "";
                if (!query.trim().isEmpty()) {
                    buscarProductos(query.trim(), true); // true = isTyping, no mostrar toasts
                } else {
                    // Si no hay texto, ocultar resultados de búsqueda
                    ocultarResultadosBusqueda();
                }
            }
        }
    }

    private void obtenerCiudadCliente() {
        SharedPreferences prefs = requireActivity().getSharedPreferences("app_prefs", Context.MODE_PRIVATE);
        String token = prefs.getString("auth_token", null);

        if (token == null || token.isEmpty()) {
            Toast.makeText(getContext(), "Debe iniciar sesión", Toast.LENGTH_SHORT).show();
            return;
        }

        if (progressBar != null) {
            progressBar.setVisibility(View.VISIBLE);
        }

        ApiService apiService = ApiClient.getClient().create(ApiService.class);
        Call<Cliente> call = apiService.getMiPerfilCliente();

        call.enqueue(new Callback<Cliente>() {
            @Override
            public void onResponse(Call<Cliente> call, Response<Cliente> response) {
                if (response.isSuccessful() && response.body() != null) {
                    Cliente cliente = response.body();
                    ciudadId = cliente.getCiudadId();
                    android.util.Log.d("HomeFragment", "Ciudad del cliente obtenida: " + ciudadId);
                    cargarEmpresas();
                } else {
                    // 404 significa que el usuario no tiene perfil de cliente aún
                    // Esto es normal para usuarios nuevos, no mostrar error
                    if (response.code() == 404) {
                        android.util.Log.d("HomeFragment", "Usuario no tiene perfil de cliente aún (404)");
                    } else {
                        android.util.Log.e("HomeFragment", "Error al obtener cliente: " + response.code() + " - " + response.message());
                    }
                    // Cargar empresas sin filtro de ciudad
                    ciudadId = null;
                    cargarEmpresas();
                }
            }

            @Override
            public void onFailure(Call<Cliente> call, Throwable t) {
                android.util.Log.e("HomeFragment", "Error de conexión al obtener cliente: " + t.getMessage());
                // Cargar empresas sin filtro de ciudad
                ciudadId = null;
                cargarEmpresas();
            }
        });
    }

    private void cargarCategorias() {
        ApiService apiService = ApiClient.getClient().create(ApiService.class);

        Call<List<Categoria>> callCategorias = apiService.getCategorias();
        callCategorias.enqueue(new Callback<List<Categoria>>() {
            @Override
            public void onResponse(Call<List<Categoria>> call, Response<List<Categoria>> response) {
                if (response.isSuccessful() && response.body() != null) {
                    categorias = response.body().stream()
                        .filter(c -> c.getActiva() != null && c.getActiva())
                        .collect(Collectors.toList());
                    
                    // Actualizar adapter con las categorías
                    if (categoriaAdapter != null) {
                        categoriaAdapter.updateList(categorias);
                    } else {
                        categoriaAdapter = new CategoriaAdapter(categorias, categoria -> {
                            Bundle args = new Bundle();
                            args.putString("categoria_id", categoria.getId());
                            Navigation.findNavController(requireView())
                                .navigate(R.id.action_homeFragment_to_productCatalogFragment, args);
                        });
                        rvCategorias.setAdapter(categoriaAdapter);
                    }
                } else {
                    android.util.Log.e("HomeFragment", "Error al cargar categorías: " + response.message());
                }
            }

            @Override
            public void onFailure(Call<List<Categoria>> call, Throwable t) {
                android.util.Log.e("HomeFragment", "Error de conexión al cargar categorías: " + t.getMessage());
            }
        });
    }

    private void cargarEmpresas() {
        if (progressBar != null) {
            progressBar.setVisibility(View.VISIBLE);
        }

        ApiService apiService = ApiClient.getClient().create(ApiService.class);
        
        // Obtener todos los perfiles comerciales
        Call<List<PerfilComercial>> callPerfiles = apiService.getPerfiles();
        callPerfiles.enqueue(new Callback<List<PerfilComercial>>() {
            @Override
            public void onResponse(Call<List<PerfilComercial>> call, Response<List<PerfilComercial>> response) {
                if (progressBar != null) {
                    progressBar.setVisibility(View.GONE);
                }

                if (response.isSuccessful() && response.body() != null) {
                    android.util.Log.d("HomeFragment", "Perfiles obtenidos: " + response.body().size());
                    
                    // Filtrar perfiles por ciudad si está disponible
                    if (ciudadId != null && !ciudadId.isEmpty()) {
                        perfilesComerciales = response.body().stream()
                            .filter(p -> p.getActivo() != null && p.getActivo() && 
                                       ciudadId.equals(p.getCiudadId()))
                            .collect(Collectors.toList());
                        android.util.Log.d("HomeFragment", "Perfiles filtrados por ciudad: " + perfilesComerciales.size());
                    } else {
                        // Si no hay ciudad, mostrar todos los perfiles activos
                        perfilesComerciales = response.body().stream()
                            .filter(p -> p.getActivo() != null && p.getActivo())
                            .collect(Collectors.toList());
                        android.util.Log.d("HomeFragment", "Perfiles sin filtro de ciudad: " + perfilesComerciales.size());
                    }
                    
                    // Si no hay categoría seleccionada, mostrar todas las empresas
                    if (categoriaSeleccionadaId == null) {
                    perfilesFiltrados = new ArrayList<>(perfilesComerciales);
                        perfilesPorCategoria = new ArrayList<>();
                    }
                    mostrarEmpresas();
                } else {
                    android.util.Log.e("HomeFragment", "Error al cargar perfiles: " + response.code() + " - " + response.message());
                    Toast.makeText(getContext(), "Error al cargar empresas: " + response.code(), Toast.LENGTH_SHORT).show();
                    // Mostrar lista vacía
                    perfilesComerciales = new ArrayList<>();
                    perfilesFiltrados = new ArrayList<>();
                    mostrarEmpresas();
                }
            }

            @Override
            public void onFailure(Call<List<PerfilComercial>> call, Throwable t) {
                if (progressBar != null) {
                    progressBar.setVisibility(View.GONE);
                }
                android.util.Log.e("HomeFragment", "Error de conexión al cargar perfiles: " + t.getMessage());
                Toast.makeText(getContext(), "Error al cargar empresas: " + t.getMessage(), Toast.LENGTH_SHORT).show();
                // Mostrar lista vacía
                perfilesComerciales = new ArrayList<>();
                perfilesFiltrados = new ArrayList<>();
                mostrarEmpresas();
            }
        });
    }

    private void mostrarEmpresas() {
        if (perfilAdapter != null) {
            perfilAdapter.updateList(perfilesFiltrados);
        } else {
            perfilAdapter = new PerfilComercialAdapter(perfilesFiltrados, perfil -> {
                Bundle args = new Bundle();
                args.putString("perfil_id", perfil.getId());
                Navigation.findNavController(requireView())
                    .navigate(R.id.action_homeFragment_to_empresaDetailFragment, args);
            });
            rvEmpresas.setAdapter(perfilAdapter);
        }
        android.util.Log.d("HomeFragment", "Empresas mostradas: " + perfilesFiltrados.size());
    }

    private void cargarProductosParaBusqueda() {
        ApiService apiService = ApiClient.getClient().create(ApiService.class);
        Call<List<Producto>> call = apiService.getProductosDisponibles();
        
        call.enqueue(new Callback<List<Producto>>() {
            @Override
            public void onResponse(Call<List<Producto>> call, Response<List<Producto>> response) {
                if (response.isSuccessful() && response.body() != null) {
                    todosProductos = response.body().stream()
                        .filter(p -> p.getDisponible() != null && p.getDisponible() && 
                                   p.getStock() != null && p.getStock() > 0)
                        .collect(Collectors.toList());
                    android.util.Log.d("HomeFragment", "Productos cargados para búsqueda: " + todosProductos.size());
                    
                    // Si hay texto en el SearchView después de cargar, ejecutar búsqueda silenciosamente
                    if (searchView != null) {
                        String query = searchView.getQuery() != null ? searchView.getQuery().toString() : "";
                        if (!query.trim().isEmpty()) {
                            buscarProductos(query.trim(), true); // true = isTyping, no mostrar toasts
                        }
                    }
                }
            }

            @Override
            public void onFailure(Call<List<Producto>> call, Throwable t) {
                android.util.Log.e("HomeFragment", "Error al cargar productos para búsqueda: " + t.getMessage());
            }
        });
    }
    
    private void cargarPerfilesParaMapa() {
        ApiService apiService = ApiClient.getClient().create(ApiService.class);
        Call<List<PerfilComercial>> call = apiService.getPerfiles();
        
        call.enqueue(new Callback<List<PerfilComercial>>() {
            @Override
            public void onResponse(Call<List<PerfilComercial>> call, Response<List<PerfilComercial>> response) {
                if (response.isSuccessful() && response.body() != null) {
                    for (PerfilComercial perfil : response.body()) {
                        if (perfil.getId() != null && perfil.getNombre() != null) {
                            perfilesMap.put(perfil.getId(), perfil.getNombre());
                        }
                    }
                    android.util.Log.d("HomeFragment", "Perfiles cargados para mapa: " + perfilesMap.size());
                }
            }

            @Override
            public void onFailure(Call<List<PerfilComercial>> call, Throwable t) {
                android.util.Log.e("HomeFragment", "Error al cargar perfiles para mapa: " + t.getMessage());
            }
        });
    }
    
    private void buscarProductos(String query, boolean isTyping) {
        if (query == null || query.trim().isEmpty()) {
            ocultarResultadosBusqueda();
            return;
        }
        
        if (todosProductos.isEmpty()) {
            // Si aún no se cargaron los productos, cargarlos primero
            cargarProductosParaBusqueda();
            // No mostrar toast aquí, solo cargar silenciosamente
            return;
        }
        
        if (progressBar != null) {
            progressBar.setVisibility(View.VISIBLE);
        }
        
            String queryLower = query.toLowerCase();
        
        // Buscar productos que coincidan con la búsqueda (nombre o descripción)
        productosBusqueda = todosProductos.stream()
                .filter(p -> (p.getNombre() != null && p.getNombre().toLowerCase().contains(queryLower)) ||
                           (p.getDescripcion() != null && p.getDescripcion().toLowerCase().contains(queryLower)))
                .collect(Collectors.toList());
        
        if (progressBar != null) {
            progressBar.setVisibility(View.GONE);
        }
        
        if (productosBusqueda.isEmpty()) {
            ocultarResultadosBusqueda();
            // Solo mostrar toast si no es mientras está escribiendo (solo al hacer submit o después de delay)
            if (!isTyping) {
                Toast.makeText(getContext(), "No se encontraron productos", Toast.LENGTH_SHORT).show();
            }
            return;
        }
        
        // Mostrar resultados de búsqueda (productos)
        mostrarResultadosBusqueda();
        
        // No mostrar toast de "encontrados" - es redundante, los resultados ya están visibles
    }
    
    private void mostrarResultadosBusqueda() {
        // Ocultar sección de empresas
        tvEmpresasTitle.setVisibility(View.GONE);
        rvEmpresas.setVisibility(View.GONE);
        
        // Mostrar sección de resultados
        tvResultadosBusqueda.setVisibility(View.VISIBLE);
        flResultadosBusqueda.setVisibility(View.VISIBLE);
        rvProductosBusqueda.setVisibility(View.VISIBLE);
        
        android.util.Log.d("HomeFragment", "Mostrando resultados: " + productosBusqueda.size() + " productos");
        
        // Configurar adapter de productos
        if (productAdapter == null) {
            productAdapter = new ProductAdapter(productosBusqueda, new ProductAdapter.OnProductClickListener() {
                @Override
                public void onProductClick(Producto producto) {
                    // Navegar a detalle del producto
                    Bundle args = new Bundle();
                    args.putString("producto_id", producto.getId());
                    Navigation.findNavController(requireView())
                        .navigate(R.id.action_homeFragment_to_productDetailFragment, args);
                }

                @Override
                public void onAddToCartClick(Producto producto) {
                    // Agregar al carrito
                    SharedPreferences prefs = requireActivity().getSharedPreferences("app_prefs", Context.MODE_PRIVATE);
                    String tipoUsuario = prefs.getString("user_tipo", "Cliente");
                    if ("Cliente".equals(tipoUsuario)) {
                        com.marketlink.utils.CartManager.getInstance().addItem(producto, 1);
                        // Toast removido - el badge del carrito ya indica que se agregó
                    }
                }

                @Override
                public void onEmpresaClick(String perfilComercialId) {
                    // Navegar a detalle de la empresa para ver todos sus productos
                    Bundle args = new Bundle();
                    args.putString("perfil_id", perfilComercialId);
                    Navigation.findNavController(requireView())
                        .navigate(R.id.action_homeFragment_to_empresaDetailFragment, args);
                }
            });
            productAdapter.setSearchMode(true); // Activar modo búsqueda
            productAdapter.setPerfilesMap(perfilesMap);
            rvProductosBusqueda.setAdapter(productAdapter);
        } else {
            // Actualizar la lista y forzar refresh
            android.util.Log.d("HomeFragment", "Actualizando adapter existente con " + productosBusqueda.size() + " productos");
            productAdapter.setSearchMode(true); // Asegurar modo búsqueda
            productAdapter.updateList(new ArrayList<>(productosBusqueda)); // Crear nueva lista para evitar problemas de referencia
            productAdapter.setPerfilesMap(perfilesMap);
            // Asegurar que el RecyclerView esté visible y actualizado
            rvProductosBusqueda.setVisibility(View.VISIBLE);
            // Forzar actualización del RecyclerView
            if (rvProductosBusqueda.getAdapter() == null) {
                rvProductosBusqueda.setAdapter(productAdapter);
            }
            rvProductosBusqueda.post(() -> {
                rvProductosBusqueda.invalidate();
                rvProductosBusqueda.requestLayout();
            });
        }
        
        android.util.Log.d("HomeFragment", "Adapter configurado. ItemCount: " + (productAdapter != null ? productAdapter.getItemCount() : 0) + ", RecyclerView visible: " + (rvProductosBusqueda.getVisibility() == View.VISIBLE));
    }
    
    private void ocultarResultadosBusqueda() {
        // Ocultar resultados de búsqueda
        tvResultadosBusqueda.setVisibility(View.GONE);
        flResultadosBusqueda.setVisibility(View.GONE);
        rvProductosBusqueda.setVisibility(View.GONE);
        
        // Limpiar lista de productos de búsqueda
        productosBusqueda = new ArrayList<>();
        
        // Mostrar sección de empresas
        tvEmpresasTitle.setVisibility(View.VISIBLE);
        rvEmpresas.setVisibility(View.VISIBLE);
        
        // Restaurar empresas según categoría o todas
        if (categoriaSeleccionadaId != null && !perfilesPorCategoria.isEmpty()) {
            perfilesFiltrados = new ArrayList<>(perfilesPorCategoria);
        } else {
            perfilesFiltrados = new ArrayList<>(perfilesComerciales);
        }
        mostrarEmpresas();
    }

    private void filtrarEmpresasPorCategoria(String categoriaId) {
        if (progressBar != null) {
            progressBar.setVisibility(View.VISIBLE);
        }

        ApiService apiService = ApiClient.getClient().create(ApiService.class);
        Call<List<Producto>> call = apiService.getProductosByCategoria(categoriaId);

        call.enqueue(new Callback<List<Producto>>() {
            @Override
            public void onResponse(Call<List<Producto>> call, Response<List<Producto>> response) {
                if (progressBar != null) {
                    progressBar.setVisibility(View.GONE);
                }

                if (response.isSuccessful() && response.body() != null) {
                    List<Producto> productos = response.body().stream()
                        .filter(p -> p.getDisponible() != null && p.getDisponible() && 
                                   p.getStock() != null && p.getStock() > 0)
                        .collect(Collectors.toList());

                    // Extraer IDs únicos de perfiles comerciales de los productos
                    List<String> perfilesIds = productos.stream()
                        .map(Producto::getPerfilComercialId)
                        .filter(id -> id != null && !id.isEmpty())
                        .distinct()
                        .collect(Collectors.toList());

                    // Filtrar empresas que tengan productos en esta categoría
                    perfilesPorCategoria = perfilesComerciales.stream()
                        .filter(p -> perfilesIds.contains(p.getId()))
                        .collect(Collectors.toList());
                    
                    // Actualizar lista de empresas mostradas
                    perfilesFiltrados = new ArrayList<>(perfilesPorCategoria);
                    mostrarEmpresas();

                    // No mostrar toasts - los resultados ya están visibles
                } else {
                    android.util.Log.e("HomeFragment", "Error al cargar productos de la categoría: " + response.code());
                }
            }

            @Override
            public void onFailure(Call<List<Producto>> call, Throwable t) {
                if (progressBar != null) {
                    progressBar.setVisibility(View.GONE);
                }
                Toast.makeText(getContext(), "Error de conexión: " + t.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }
    
    // Método auxiliar para eliminar elevación de todos los hijos de un ViewGroup
    private void removeElevationFromViewGroup(android.view.ViewGroup viewGroup) {
        for (int i = 0; i < viewGroup.getChildCount(); i++) {
            android.view.View child = viewGroup.getChildAt(i);
            child.setElevation(0f);
            child.setStateListAnimator(null);
            if (child instanceof android.view.ViewGroup) {
                removeElevationFromViewGroup((android.view.ViewGroup) child);
            }
        }
    }
}

