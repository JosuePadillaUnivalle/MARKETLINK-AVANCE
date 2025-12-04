package com.marketlink.fragments.tracking;

import android.Manifest;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.location.Location;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.LatLngBounds;
import com.google.android.gms.maps.model.Marker;
import com.google.android.gms.maps.model.MarkerOptions;
import com.google.android.gms.maps.model.Polyline;
import com.google.android.gms.maps.model.PolylineOptions;
import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.marketlink.R;
import com.marketlink.models.DirectionsResponse;
import com.marketlink.models.PerfilComercial;
import com.marketlink.models.Pedido;
import com.marketlink.models.UpdateEstadoRequest;
import com.marketlink.models.UpdateRepartidorRequest;
import com.marketlink.network.ApiClient;
import com.marketlink.network.ApiService;
import com.marketlink.network.GoogleDirectionsClient;
import com.marketlink.network.GoogleDirectionsService;
import com.marketlink.utils.PolyUtil;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class TrackingFragment extends Fragment implements OnMapReadyCallback, GoogleMap.OnMapClickListener {

    private static final int LOCATION_PERMISSION_REQUEST_CODE = 1001;

    private GoogleMap googleMap;
    private SupportMapFragment mapFragment;
    private FusedLocationProviderClient fusedLocationClient;

    private TextView tvOrderId;
    private TextView tvClientInfo;
    private TextView tvEta;
    private TextView tvStatus;
    private LinearProgressIndicator progressDelivery;
    private MaterialButton btnReassign;
    private MaterialButton btnMarkDelivered;
    private BottomSheetBehavior<View> bottomSheetBehavior;
    
    // Datos del pedido
    private String pedidoId;
    private String pedidoPerfilId;
    private String pedidoStatus;

    // Ubicaciones
    private LatLng empresaLocation;
    private LatLng clienteLocation;
    private Marker empresaMarker;
    private Marker clienteMarker;
    private Marker motoMarker;
    private Polyline rutaLine;
    private Polyline rutaRecorridaLine;
    
    // Ruta completa para animación
    private List<LatLng> rutaCompleta;
    private int duracionRutaSegundos = 15; // Duración por defecto en segundos
    private boolean animacionCompletada = false;
    
    // Factor de velocidad de la moto (menor = más rápido)
    // 0.3 = 3x más rápido, 0.5 = 2x más rápido, 1.0 = velocidad normal
    private static final float VELOCIDAD_MOTO = 0.3f; // 3x más rápido
    
    // API Key de Google Maps
    private String googleMapsApiKey;
    
    // Simulación de estados
    private Handler simulationHandler;
    private Runnable simulationRunnable;
    private Handler animacionHandler;
    private Runnable animacionRunnable;
    private int simulationStep = 0;
    
    // Executor para operaciones en segundo plano
    private ExecutorService backgroundExecutor;
    
    // Constantes de tiempo
    private static final int SIMULATION_DELAY_MS = 5000; // 5 segundos
    
    // Estados de simulación (app)
    private static final String ESTADO_PREPARANDO = "Preparando";
    private static final String ESTADO_PENDIENTE = "Pendiente";
    private static final String ESTADO_EN_RUTA = "En Ruta";
    private static final String ESTADO_ENTREGADO = "Entregado";
    
    // Estados del backend
    private static final String ESTADO_BACKEND_PREPARACION = "EnPreparacion";
    private static final String ESTADO_BACKEND_PENDIENTE = "Pendiente";
    private static final String ESTADO_BACKEND_EN_CAMINO = "EnCamino";
    private static final String ESTADO_BACKEND_ENTREGADO = "Entregado";
    
    // Mapeo de estados de app a backend
    private String mapearEstadoABackend(String estadoApp) {
        switch (estadoApp) {
            case ESTADO_PREPARANDO:
                return ESTADO_BACKEND_PREPARACION;
            case ESTADO_PENDIENTE:
                return ESTADO_BACKEND_PENDIENTE;
            case ESTADO_EN_RUTA:
                return ESTADO_BACKEND_EN_CAMINO;
            case ESTADO_ENTREGADO:
                return ESTADO_BACKEND_ENTREGADO;
            default:
                return estadoApp;
        }
    }
    
    // Mapeo de estados de backend a app
    private String mapearEstadoDeBackend(String estadoBackend) {
        if (estadoBackend == null) return ESTADO_PENDIENTE;
        
        switch (estadoBackend) {
            case ESTADO_BACKEND_PREPARACION:
                return ESTADO_PREPARANDO;
            case ESTADO_BACKEND_PENDIENTE:
                return ESTADO_PENDIENTE;
            case ESTADO_BACKEND_EN_CAMINO:
                return ESTADO_EN_RUTA;
            case ESTADO_BACKEND_ENTREGADO:
                return ESTADO_ENTREGADO;
            default:
                return estadoBackend;
        }
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_tracking, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        // Leer argumentos del pedido
        if (getArguments() != null) {
            pedidoId = getArguments().getString("pedido_id", "N/A");
            pedidoPerfilId = getArguments().getString("pedido_perfil_id", null);
            pedidoStatus = getArguments().getString("pedido_status", ESTADO_PREPARANDO);
            
            // Leer ubicación del pedido si está disponible
            if (getArguments().containsKey("pedido_lat") && getArguments().containsKey("pedido_lng")) {
                double lat = getArguments().getDouble("pedido_lat");
                double lng = getArguments().getDouble("pedido_lng");
                clienteLocation = new LatLng(lat, lng);
            }
        }

        // Initialize views
        View bottomSheet = view.findViewById(R.id.bottom_sheet);
        tvOrderId = view.findViewById(R.id.tv_order_id);
        tvClientInfo = view.findViewById(R.id.tv_client_info);
        tvEta = view.findViewById(R.id.tv_eta);
        tvStatus = view.findViewById(R.id.tv_status);
        progressDelivery = view.findViewById(R.id.progress_delivery);
        btnReassign = view.findViewById(R.id.btn_reassign);
        btnMarkDelivered = view.findViewById(R.id.btn_mark_delivered);

        // Setup BottomSheet behavior
        if (bottomSheet != null) {
            bottomSheetBehavior = BottomSheetBehavior.from(bottomSheet);
            bottomSheetBehavior.setPeekHeight(400);
            bottomSheetBehavior.setHideable(false);
        }

        // Inicializar cliente de ubicación
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(requireActivity());

        // Obtener API Key de Google Maps desde AndroidManifest
        try {
            PackageManager pm = requireActivity().getPackageManager();
            String packageName = requireActivity().getPackageName();
            
            // Verificar que tenemos permiso para obtener información de la aplicación
            if (pm != null && packageName != null) {
                ApplicationInfo appInfo = pm.getApplicationInfo(packageName, PackageManager.GET_META_DATA);
                if (appInfo != null && appInfo.metaData != null) {
                    googleMapsApiKey = appInfo.metaData.getString("com.google.android.geo.API_KEY");
                }
            }
        } catch (PackageManager.NameNotFoundException e) {
            android.util.Log.e("Tracking", "Error al obtener información de la aplicación: " + e.getMessage());
        } catch (SecurityException e) {
            android.util.Log.e("Tracking", "Error de seguridad al obtener información de la aplicación: " + e.getMessage());
        } catch (Exception e) {
            android.util.Log.e("Tracking", "Error inesperado al obtener API Key: " + e.getMessage());
        }

        // Setup Google Maps
        mapFragment = (SupportMapFragment) getChildFragmentManager().findFragmentById(R.id.map_fragment);
        if (mapFragment != null) {
            mapFragment.getMapAsync(this);
        }

        // Cargar datos del pedido y perfil comercial
        loadTrackingData();
        
        // Cargar estado real del pedido desde el backend
        cargarEstadoRealDelPedido();

        // Setup action buttons
        btnReassign.setOnClickListener(v -> {
            Toast.makeText(getContext(), "Reasignar repartidor", Toast.LENGTH_SHORT).show();
        });

        btnMarkDelivered.setOnClickListener(v -> {
            detenerSimulacion();
            pedidoStatus = ESTADO_ENTREGADO;
            actualizarEstado(ESTADO_ENTREGADO);
            actualizarEstadoEnBackend(ESTADO_ENTREGADO);
            Toast.makeText(getContext(), "Pedido marcado como entregado ✓", Toast.LENGTH_SHORT).show();
        });
    }

    @Override
    public void onMapReady(GoogleMap map) {
        googleMap = map;
        
        // Configurar el mapa
        if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED) {
            googleMap.setMyLocationEnabled(true);
            googleMap.getUiSettings().setMyLocationButtonEnabled(true);
        } else {
            ActivityCompat.requestPermissions(requireActivity(),
                    new String[]{Manifest.permission.ACCESS_FINE_LOCATION},
                    LOCATION_PERMISSION_REQUEST_CODE);
        }
        
        googleMap.getUiSettings().setZoomControlsEnabled(true);
        googleMap.getUiSettings().setCompassEnabled(true);
        // Configurar listener de clics según el estado inicial
        actualizarPermisosMapa();
        
        // Cargar ubicación de la empresa
        if (pedidoPerfilId != null) {
            cargarUbicacionEmpresa();
        }
        
        // Si ya tenemos la ubicación del pedido, establecerla directamente
        if (clienteLocation != null) {
            establecerUbicacionCliente(clienteLocation);
        } else {
            // Si no está disponible, permitir que el usuario la establezca
            obtenerUbicacionCliente();
        }
        
        // Si el pedido ya tiene un estado avanzado, restaurarlo después de que el mapa esté listo
        // Verificar si ya se cargó el estado desde el backend
        if (pedidoId != null && !pedidoId.equals("N/A")) {
            // Si ya tenemos el estado cargado, restaurarlo ahora que el mapa está listo
            // Esto es importante cuando se vuelve a entrar al fragment
            final String estadoActualParaRestaurar = pedidoStatus;
            new Handler(Looper.getMainLooper()).postDelayed(() -> {
                if (estadoActualParaRestaurar != null && !ESTADO_PREPARANDO.equals(estadoActualParaRestaurar)) {
                    // El estado ya fue cargado, solo necesitamos restaurar la visualización
                    if (empresaLocation != null && clienteLocation != null) {
                        restaurarEstadoDelPedido(estadoActualParaRestaurar, null);
                    }
                }
            }, 300);
        }
    }

    @Override
    public void onMapClick(LatLng point) {
        // Solo permitir cambiar ubicación si el pedido está en "Preparando" o "Pendiente"
        // Una vez que está "En Ruta" o "Entregado", la ubicación está bloqueada
        if (ESTADO_PREPARANDO.equals(pedidoStatus) || ESTADO_PENDIENTE.equals(pedidoStatus)) {
            establecerUbicacionCliente(point);
        } else {
            // Mostrar mensaje informativo si intenta cambiar la ubicación durante el envío
            Toast.makeText(getContext(), "No puedes cambiar la ubicación mientras el pedido está en ruta", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == LOCATION_PERMISSION_REQUEST_CODE) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                if (googleMap != null) {
                    googleMap.setMyLocationEnabled(true);
                    googleMap.getUiSettings().setMyLocationButtonEnabled(true);
                }
                obtenerUbicacionCliente();
            }
        }
    }

    private void loadTrackingData() {
        // Mostrar información del pedido
        tvOrderId.setText("Pedido #" + pedidoId);
        if (clienteLocation != null) {
            tvClientInfo.setText("Ubicación de entrega establecida");
        } else {
            tvClientInfo.setText("Establece tu ubicación tocando el mapa");
        }
        actualizarEstado(pedidoStatus);
    }
    
    private void cargarEstadoRealDelPedido() {
        if (pedidoId == null || pedidoId.equals("N/A")) {
            // Si no hay pedidoId, iniciar simulación con el estado de los argumentos
            if (ESTADO_PREPARANDO.equals(pedidoStatus)) {
                iniciarSimulacion();
            } else {
                actualizarEstado(pedidoStatus);
            }
            return;
        }
        
        ApiService apiService = ApiClient.getClient().create(ApiService.class);
        Call<Pedido> call = apiService.getPedido(pedidoId);
        
        call.enqueue(new Callback<Pedido>() {
            @Override
            public void onResponse(Call<Pedido> call, Response<Pedido> response) {
                if (response.isSuccessful() && response.body() != null) {
                    Pedido pedido = response.body();
                    
                    // Actualizar estado real del pedido desde el backend
                    String estadoBackend = pedido.getEstado();
                    if (estadoBackend != null && !estadoBackend.isEmpty()) {
                        // Convertir estado del backend a estado de la app
                        String estadoApp = mapearEstadoDeBackend(estadoBackend);
                        
                        // Si el estado de los argumentos es "Preparando" (pedido nuevo), 
                        // usar ese estado para iniciar la simulación
                        // Si no, usar el estado real del backend convertido
                        if (!ESTADO_PREPARANDO.equals(pedidoStatus)) {
                            pedidoStatus = estadoApp;
                        }
                        
                        // Si el pedido está "En Ruta" en el backend pero no tenemos timestamp local,
                        // guardar la fecha de actualización como timestamp de inicio
                        if (ESTADO_EN_RUTA.equals(estadoApp)) {
                            SharedPreferences prefs = requireActivity().getSharedPreferences("app_prefs", Context.MODE_PRIVATE);
                            long timestampLocal = prefs.getLong("pedido_" + pedidoId + "_en_ruta_timestamp", 0);
                            if (timestampLocal == 0 && pedido.getFechaActualizacion() != null) {
                                // Guardar timestamp de cuando cambió a "En Ruta" (usando fechaActualizacion)
                                prefs.edit().putLong("pedido_" + pedidoId + "_en_ruta_timestamp", pedido.getFechaActualizacion().getTime()).apply();
                            }
                        }
                    }
                    
                    // Cargar ubicación del pedido
                    if (pedido.getLatitudEntrega() != null && pedido.getLongitudEntrega() != null) {
                        clienteLocation = new LatLng(pedido.getLatitudEntrega(), pedido.getLongitudEntrega());
                        establecerUbicacionCliente(clienteLocation);
                        if (pedido.getDireccionEntrega() != null) {
                            tvClientInfo.setText(pedido.getDireccionEntrega());
                        }
                    }
                    
                    // Restaurar ruta desde el backend si existe
                    if (pedido.getRutaGeometry() != null && !pedido.getRutaGeometry().isEmpty()) {
                        try {
                            List<LatLng> rutaRestaurada = PolyUtil.decode(pedido.getRutaGeometry());
                            if (!rutaRestaurada.isEmpty()) {
                                rutaCompleta = rutaRestaurada;
                                if (pedido.getDuracionRutaSegundos() != null) {
                                    duracionRutaSegundos = pedido.getDuracionRutaSegundos();
                                }
                                // Dibujar ruta restaurada
                                if (googleMap != null) {
                                    if (rutaLine != null) {
                                        rutaLine.remove();
                                    }
                                    rutaLine = googleMap.addPolyline(new PolylineOptions()
                                            .addAll(rutaRestaurada)
                                            .width(8f)
                                            .color(ContextCompat.getColor(requireContext(), android.R.color.darker_gray))
                                            .geodesic(false));
                                }
                            }
                        } catch (Exception e) {
                            android.util.Log.e("Tracking", "Error al decodificar ruta del backend: " + e.getMessage());
                        }
                    }
                    
                    // Restaurar estado y visualización según el estado
                    // Si viene como "Preparando" desde argumentos, iniciar simulación
                    // Si viene como "Pendiente" desde backend, continuar desde ahí
                    String estadoApp = mapearEstadoDeBackend(pedido.getEstado());
                    
                    // Si el estado del backend es "En Ruta" y tenemos progreso, guardarlo
                    if (ESTADO_EN_RUTA.equals(estadoApp)) {
                        SharedPreferences prefs = requireActivity().getSharedPreferences("app_prefs", Context.MODE_PRIVATE);
                        // Si hay progreso en el backend, usarlo
                        if (pedido.getProgresoRuta() != null) {
                            prefs.edit().putFloat("pedido_" + pedidoId + "_progreso_moto", pedido.getProgresoRuta().floatValue()).apply();
                            prefs.edit().putLong("pedido_" + pedidoId + "_ultima_actualizacion", System.currentTimeMillis()).apply();
                        }
                        // Si hay posición del repartidor, guardarla también para referencia
                        if (pedido.getLatitudRepartidor() != null && pedido.getLongitudRepartidor() != null) {
                            prefs.edit().putFloat("pedido_" + pedidoId + "_moto_lat", pedido.getLatitudRepartidor().floatValue()).apply();
                            prefs.edit().putFloat("pedido_" + pedidoId + "_moto_lng", pedido.getLongitudRepartidor().floatValue()).apply();
                        }
                    }
                    
                    // Actualizar pedidoStatus con el estado real del backend
                    pedidoStatus = estadoApp;
                    
                    // Crear variables finales para usar en lambda
                    final String estadoFinal = estadoApp;
                    final Date fechaFinal = pedido.getFechaActualizacion();
                    
                    // Esperar a que el mapa esté listo antes de restaurar el estado
                    if (googleMap != null) {
                        restaurarEstadoDelPedido(estadoFinal, fechaFinal);
                    } else {
                        // Si el mapa no está listo, guardar el estado y restaurarlo cuando esté listo
                        // Esto se manejará en onMapReady
                        new Handler(Looper.getMainLooper()).postDelayed(() -> {
                            if (googleMap != null) {
                                restaurarEstadoDelPedido(estadoFinal, fechaFinal);
                            }
                        }, 500);
                    }
                } else {
                    // Si falla, usar el estado de los argumentos
                    if (ESTADO_PREPARANDO.equals(pedidoStatus)) {
                        iniciarSimulacion();
                    } else {
                        actualizarEstado(pedidoStatus);
                    }
                }
            }

            @Override
            public void onFailure(Call<Pedido> call, Throwable t) {
                // Si falla, usar el estado de los argumentos
                if (ESTADO_PREPARANDO.equals(pedidoStatus)) {
                    iniciarSimulacion();
                } else {
                    actualizarEstado(pedidoStatus);
                }
            }
        });
    }
    
    private void restaurarEstadoDelPedido(String estado, Date fechaActualizacion) {
        if (estado == null) {
            estado = pedidoStatus;
        }
        
        pedidoStatus = estado;
        actualizarEstado(estado);
        
        // Asegurar que los permisos del mapa estén configurados
        if (googleMap != null) {
            actualizarPermisosMapa();
        }
        
        // Si el mapa aún no está listo, esperar a que esté listo
        if (googleMap == null) {
            // El mapa se configurará cuando esté listo en onMapReady
            return;
        }
        
        switch (estado) {
            case ESTADO_PREPARANDO:
                // Iniciar simulación desde el principio
                iniciarSimulacion();
                break;
                
            case ESTADO_PENDIENTE:
                // El pedido está listo, esperando repartidor
                // Continuar la simulación desde el paso 2 (En Ruta)
                continuarSimulacionDesdePendiente();
                break;
                
            case ESTADO_EN_RUTA:
                // El pedido está en ruta, calcular posición basada en tiempo transcurrido
                if (empresaLocation != null && clienteLocation != null) {
                    // Si ya tenemos la ruta cargada, usarla directamente
                    if (rutaCompleta != null && !rutaCompleta.isEmpty()) {
                        // Dibujar ruta si no está dibujada
                        if (rutaLine == null) {
                            dibujarRuta();
                        }
                        // Calcular y mostrar posición inmediatamente, luego iniciar animación
                        calcularYMostrarPosicionMoto(fechaActualizacion);
                    } else {
                        // Si no tenemos la ruta, obtenerla primero
                        dibujarRuta();
                        // Esperar a que la ruta se dibuje antes de calcular posición
                        final Date fechaFinalParaCalcular = fechaActualizacion;
                        new Handler(Looper.getMainLooper()).postDelayed(() -> {
                            if (rutaCompleta != null && !rutaCompleta.isEmpty()) {
                                calcularYMostrarPosicionMoto(fechaFinalParaCalcular);
                            }
                        }, 1000);
                    }
                } else {
                    // Si no tenemos las ubicaciones, cargarlas primero
                    if (pedidoPerfilId != null && empresaLocation == null) {
                        cargarUbicacionEmpresa();
                    }
                    if (clienteLocation == null) {
                        obtenerUbicacionCliente();
                    }
                    // Después de cargar ubicaciones, restaurar estado
                    final String estadoFinalParaRestaurar = estado;
                    final Date fechaFinalParaRestaurar = fechaActualizacion;
                    new Handler(Looper.getMainLooper()).postDelayed(() -> {
                        if (empresaLocation != null && clienteLocation != null) {
                            restaurarEstadoDelPedido(estadoFinalParaRestaurar, fechaFinalParaRestaurar);
                        }
                    }, 1500);
                }
                break;
                
            case ESTADO_ENTREGADO:
                // El pedido ya fue entregado, mostrar moto en destino
                if (empresaLocation != null && clienteLocation != null) {
                    dibujarRuta();
                    new Handler(Looper.getMainLooper()).postDelayed(() -> {
                        if (rutaCompleta != null && !rutaCompleta.isEmpty()) {
                            mostrarMotoEnDestino();
                        }
                    }, 1000);
                }
                break;
        }
    }
    
    private void calcularYMostrarPosicionMoto(Date fechaActualizacion) {
        if (rutaCompleta == null || rutaCompleta.isEmpty() || googleMap == null) {
            return;
        }
        
        float progreso = 0.0f;
        long tiempoInicioRuta = 0;
        
        // Intentar obtener progreso guardado primero
        SharedPreferences prefs = requireActivity().getSharedPreferences("app_prefs", Context.MODE_PRIVATE);
        float progresoGuardado = prefs.getFloat("pedido_" + pedidoId + "_progreso_moto", -1);
        long ultimaActualizacion = prefs.getLong("pedido_" + pedidoId + "_ultima_actualizacion", 0);
        
        // Si hay progreso guardado, usarlo como base
        if (progresoGuardado >= 0) {
            long tiempoActual = System.currentTimeMillis();
            long tiempoDesdeGuardado = ultimaActualizacion > 0 ? 
                (tiempoActual - ultimaActualizacion) / 1000 : 0; // en segundos
            
            // Si el progreso guardado es reciente (menos de 5 minutos), continuar desde ahí
            if (tiempoDesdeGuardado < 300 && duracionRutaSegundos > 0 && ultimaActualizacion > 0) {
                // Calcular progreso adicional desde el último guardado
                float progresoAdicional = (float) tiempoDesdeGuardado / duracionRutaSegundos;
                progreso = progresoGuardado + progresoAdicional;
                
                // Limitar progreso entre 0 y 1
                if (progreso < 0) progreso = 0;
                if (progreso > 1) progreso = 1;
                
                android.util.Log.d("Tracking", "Progreso restaurado: " + progresoGuardado + " + " + progresoAdicional + " = " + progreso);
            } else if (progresoGuardado > 0 && progresoGuardado < 1.0f) {
                // Si el progreso es válido pero antiguo, usarlo directamente y continuar animación
                progreso = progresoGuardado;
                android.util.Log.d("Tracking", "Progreso restaurado (antiguo pero válido): " + progreso);
            } else {
                // El progreso guardado es muy antiguo o inválido, calcular desde cero
                progresoGuardado = -1;
            }
        }
        
        // Si no hay progreso guardado válido, calcular desde timestamp
        if (progresoGuardado < 0) {
            long timestampLocal = prefs.getLong("pedido_" + pedidoId + "_en_ruta_timestamp", 0);
            
            if (timestampLocal > 0) {
                // Usar timestamp local guardado cuando cambió a "En Ruta"
                tiempoInicioRuta = timestampLocal;
            } else if (fechaActualizacion != null && ESTADO_EN_RUTA.equals(pedidoStatus)) {
                // Si no hay timestamp local, usar fecha de actualización del backend
                tiempoInicioRuta = fechaActualizacion.getTime();
            }
            
            // Calcular progreso basado en tiempo transcurrido
            if (tiempoInicioRuta > 0 && duracionRutaSegundos > 0 && ESTADO_EN_RUTA.equals(pedidoStatus)) {
                long tiempoActual = System.currentTimeMillis();
                long tiempoTranscurrido = (tiempoActual - tiempoInicioRuta) / 1000; // en segundos
                
                // Calcular progreso (0.0 a 1.0)
                progreso = (float) tiempoTranscurrido / duracionRutaSegundos;
                
                // Limitar progreso entre 0 y 1
                if (progreso < 0) progreso = 0;
                if (progreso > 1) progreso = 1;
                
                // Debug: mostrar tiempo transcurrido
                android.util.Log.d("Tracking", "Tiempo transcurrido: " + tiempoTranscurrido + "s de " + duracionRutaSegundos + "s. Progreso: " + progreso);
            }
        }
        
        // Si el progreso es >= 1, la moto ya llegó
        if (progreso >= 1.0f) {
            mostrarMotoEnDestino();
            // Si aún no está marcado como entregado, marcarlo
            if (!ESTADO_ENTREGADO.equals(pedidoStatus)) {
                marcarComoEntregado();
            }
        } else {
            // Calcular posición actual de la moto
            LatLng posicionMoto = obtenerPosicionEnRuta(rutaCompleta, progreso);
            
            if (posicionMoto != null) {
                // Remover marcador anterior si existe
                if (motoMarker != null) {
                    motoMarker.remove();
                }
                
                // Crear marcador de moto en la posición calculada
                motoMarker = googleMap.addMarker(new MarkerOptions()
                        .position(posicionMoto)
                        .title("Repartidor")
                        .snippet("En camino"));
                
                // Dibujar ruta recorrida hasta la posición actual
                if (rutaRecorridaLine != null) {
                    rutaRecorridaLine.remove();
                }
                
                // Obtener puntos de la ruta hasta la posición actual
                List<LatLng> rutaRecorrida = new ArrayList<>();
                float distanciaTotal = 0;
                List<Float> distancias = new ArrayList<>();
                
                for (int i = 0; i < rutaCompleta.size() - 1; i++) {
                    float distancia = calcularDistancia(rutaCompleta.get(i), rutaCompleta.get(i + 1));
                    distancias.add(distancia);
                    distanciaTotal += distancia;
                }
                
                if (distanciaTotal > 0) {
                    float distanciaObjetivo = distanciaTotal * progreso;
                    float distanciaAcumulada = 0;
                    
                    rutaRecorrida.add(rutaCompleta.get(0));
                    
                    for (int i = 0; i < rutaCompleta.size() - 1; i++) {
                        float distanciaSegmento = distancias.get(i);
                        
                        if (distanciaAcumulada + distanciaSegmento >= distanciaObjetivo) {
                            // Agregar posición final
                            rutaRecorrida.add(posicionMoto);
                            break;
                        } else {
                            rutaRecorrida.add(rutaCompleta.get(i + 1));
                            distanciaAcumulada += distanciaSegmento;
                        }
                    }
                }
                
                // Dibujar línea de ruta recorrida
                if (!rutaRecorrida.isEmpty()) {
                    rutaRecorridaLine = googleMap.addPolyline(new PolylineOptions()
                            .addAll(rutaRecorrida)
                            .width(10f)
                            .color(ContextCompat.getColor(requireContext(), R.color.colorPrimary))
                            .geodesic(false));
                }
                
                // Actualizar progreso en la UI
                int progressValue = 70 + (int)(progreso * 25); // De 70% a 95%
                progressDelivery.setProgress(progressValue);
                
                // Actualizar posición en el backend
                actualizarPosicionRepartidorEnBackend(
                    posicionMoto.latitude,
                    posicionMoto.longitude,
                    progreso
                );
                
                // Continuar animación desde donde quedó si aún no llegó
                if (progreso < 1.0f) {
                    // Detener animación anterior si existe
                    if (animacionHandler != null && animacionRunnable != null) {
                        animacionHandler.removeCallbacks(animacionRunnable);
                    }
                    // Pequeño delay para asegurar que el marcador esté creado
                    final float progresoFinal = progreso;
                    new Handler(Looper.getMainLooper()).postDelayed(() -> {
                        continuarAnimacionDesdeProgreso(progresoFinal);
                    }, 100);
                }
            }
        }
    }
    
    private void continuarAnimacionDesdeProgreso(float progresoInicial) {
        if (rutaCompleta == null || rutaCompleta.isEmpty() || googleMap == null) {
            return;
        }
        
        // Detener animación anterior si existe
        if (animacionHandler != null && animacionRunnable != null) {
            animacionHandler.removeCallbacks(animacionRunnable);
        }
        
        // Asegurar que el marcador de moto existe
        if (motoMarker == null) {
            LatLng posicionInicial = obtenerPosicionEnRuta(rutaCompleta, progresoInicial);
            if (posicionInicial != null) {
                motoMarker = googleMap.addMarker(new MarkerOptions()
                        .position(posicionInicial)
                        .title("Repartidor")
                        .snippet("En camino"));
            } else {
                return; // No podemos continuar sin posición inicial
            }
        }
        
        // Calcular tiempo restante
        float tiempoRestante = (1.0f - progresoInicial) * duracionRutaSegundos * 1000; // en milisegundos
        final int totalPasos = Math.max(30, Math.min(100, rutaCompleta.size() * 2));
        final long intervalo = Math.max(50, (long)(tiempoRestante / totalPasos)); // Mínimo 50ms entre actualizaciones
        
        if (intervalo <= 0 || tiempoRestante <= 0) {
            // Ya debería haber llegado
            mostrarMotoEnDestino();
            return;
        }
        
        animacionHandler = new Handler(Looper.getMainLooper());
        final float[] progresoActual = {progresoInicial};
        final int[] pasoActual = {(int)(progresoInicial * totalPasos)};
        
        animacionRunnable = new Runnable() {
            @Override
            public void run() {
                if (progresoActual[0] >= 1.0f || motoMarker == null) {
                    // Animación completada
                    mostrarMotoEnDestino();
                    animacionCompletada = true;
                    marcarComoEntregado();
                    // Limpiar progreso guardado
                    limpiarProgresoGuardado();
                    return;
                }
                
                progresoActual[0] += (1.0f / totalPasos);
                
                if (progresoActual[0] > 1.0f) {
                    progresoActual[0] = 1.0f;
                }
                
                // Obtener posición actual en la ruta
                LatLng posicionActual = obtenerPosicionEnRuta(rutaCompleta, progresoActual[0]);
                
                if (posicionActual != null && motoMarker != null) {
                    // Actualizar posición del marcador de moto
                    motoMarker.setPosition(posicionActual);
                    
                    // Guardar progreso y actualizar backend cada 5 pasos
                    if (pasoActual[0] % 5 == 0) {
                        guardarProgresoMotoActual(progresoActual[0]);
                        actualizarPosicionRepartidorEnBackend(
                            posicionActual.latitude,
                            posicionActual.longitude,
                            progresoActual[0]
                        );
                    }
                    
                    // Actualizar línea de ruta recorrida
                    if (rutaRecorridaLine != null) {
                        List<LatLng> puntosRecorridos = new ArrayList<>();
                        float distanciaTotal = 0;
                        List<Float> distancias = new ArrayList<>();
                        
                        for (int i = 0; i < rutaCompleta.size() - 1; i++) {
                            float distancia = calcularDistancia(rutaCompleta.get(i), rutaCompleta.get(i + 1));
                            distancias.add(distancia);
                            distanciaTotal += distancia;
                        }
                        
                        if (distanciaTotal > 0) {
                            float distanciaObjetivo = distanciaTotal * progresoActual[0];
                            float distanciaAcumulada = 0;
                            
                            puntosRecorridos.add(rutaCompleta.get(0));
                            
                            for (int i = 0; i < rutaCompleta.size() - 1; i++) {
                                float distanciaSegmento = distancias.get(i);
                                
                                if (distanciaAcumulada + distanciaSegmento >= distanciaObjetivo) {
                                    puntosRecorridos.add(posicionActual);
                                    break;
                                } else {
                                    puntosRecorridos.add(rutaCompleta.get(i + 1));
                                    distanciaAcumulada += distanciaSegmento;
                                }
                            }
                            
                            rutaRecorridaLine.setPoints(puntosRecorridos);
                        }
                    }
                    
                    // Actualizar progreso en la UI
                    int progressValue = 70 + (int)(progresoActual[0] * 25);
                    progressDelivery.setProgress(progressValue);
                }
                
                pasoActual[0]++;
                // Continuar la animación solo si el handler y el runnable siguen siendo válidos
                if (animacionHandler != null && animacionRunnable != null && motoMarker != null) {
                    animacionHandler.postDelayed(this, intervalo);
                }
            }
        };
        
        // Iniciar la animación
        if (motoMarker != null && intervalo > 0) {
            animacionHandler.postDelayed(animacionRunnable, intervalo);
            android.util.Log.d("Tracking", "Animación continuada desde progreso: " + progresoInicial + ". Intervalo: " + intervalo + "ms");
        } else {
            android.util.Log.e("Tracking", "No se pudo continuar animación. motoMarker: " + (motoMarker != null) + ", intervalo: " + intervalo);
        }
    }
    
    private void mostrarMotoEnDestino() {
        if (googleMap == null || clienteLocation == null || rutaCompleta == null || rutaCompleta.isEmpty()) {
            return;
        }
        
        // Remover marcador anterior si existe
        if (motoMarker != null) {
            motoMarker.remove();
        }
        
        // Crear marcador de moto en el destino
        motoMarker = googleMap.addMarker(new MarkerOptions()
                .position(clienteLocation)
                .title("Repartidor")
                .snippet("Llegó al destino"));
        
        // Dibujar ruta completa como recorrida
        if (rutaRecorridaLine != null) {
            rutaRecorridaLine.remove();
        }
        
        rutaRecorridaLine = googleMap.addPolyline(new PolylineOptions()
                .addAll(rutaCompleta)
                .width(10f)
                .color(ContextCompat.getColor(requireContext(), R.color.colorPrimary))
                .geodesic(false));
    }

    private void cargarUbicacionEmpresa() {
        ApiService apiService = ApiClient.getClient().create(ApiService.class);
        Call<PerfilComercial> call = apiService.getPerfil(pedidoPerfilId);
        
        call.enqueue(new Callback<PerfilComercial>() {
            @Override
            public void onResponse(Call<PerfilComercial> call, Response<PerfilComercial> response) {
                if (response.isSuccessful() && response.body() != null) {
                    PerfilComercial perfil = response.body();
                    if (perfil.getLatitud() != null && perfil.getLongitud() != null) {
                        empresaLocation = new LatLng(perfil.getLatitud(), perfil.getLongitud());
                        agregarMarcadorEmpresa();
                        actualizarVistaMapa();
                    }
                }
            }

            @Override
            public void onFailure(Call<PerfilComercial> call, Throwable t) {
                Toast.makeText(getContext(), "Error al cargar ubicación de la empresa", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void obtenerUbicacionCliente() {
        if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            return;
        }

        fusedLocationClient.getLastLocation().addOnSuccessListener(location -> {
            if (location != null) {
                LatLng ubicacion = new LatLng(location.getLatitude(), location.getLongitude());
                establecerUbicacionCliente(ubicacion);
            }
        });
    }

    private void establecerUbicacionCliente(LatLng ubicacion) {
        clienteLocation = ubicacion;
        
        // Remover marcador anterior si existe
        if (clienteMarker != null) {
            clienteMarker.remove();
        }
        
        // Agregar nuevo marcador
        if (googleMap != null) {
            clienteMarker = googleMap.addMarker(new MarkerOptions()
                    .position(clienteLocation)
                    .title("Tu ubicación")
                    .snippet("Toca para cambiar"));
            
            actualizarVistaMapa();
            
            // Actualizar texto informativo
            tvClientInfo.setText("Ubicación establecida");
            
            // Si ya tenemos la ubicación de la empresa y el pedido está en ruta o entregado, dibujar ruta
            if (empresaLocation != null && (ESTADO_EN_RUTA.equals(pedidoStatus) || ESTADO_ENTREGADO.equals(pedidoStatus))) {
                dibujarRuta();
            }
        }
    }

    private void agregarMarcadorEmpresa() {
        if (googleMap != null && empresaLocation != null) {
            if (empresaMarker != null) {
                empresaMarker.remove();
            }
            
            empresaMarker = googleMap.addMarker(new MarkerOptions()
                    .position(empresaLocation)
                    .title("Empresa")
                    .snippet("Preparando tu pedido"));
        }
    }

    private void actualizarVistaMapa() {
        if (googleMap == null) return;
        
        if (empresaLocation != null && clienteLocation != null) {
            // Ajustar cámara para mostrar ambos puntos
            LatLngBounds.Builder builder = new LatLngBounds.Builder();
            builder.include(empresaLocation);
            builder.include(clienteLocation);
            LatLngBounds bounds = builder.build();
            
            int padding = 150; // padding en píxeles
            googleMap.moveCamera(CameraUpdateFactory.newLatLngBounds(bounds, padding));
        } else if (empresaLocation != null) {
            googleMap.moveCamera(CameraUpdateFactory.newLatLngZoom(empresaLocation, 15f));
        } else if (clienteLocation != null) {
            googleMap.moveCamera(CameraUpdateFactory.newLatLngZoom(clienteLocation, 15f));
        }
    }

    private void dibujarRuta() {
        if (googleMap == null || empresaLocation == null || clienteLocation == null) {
            return;
        }
        
        // Remover línea anterior si existe
        if (rutaLine != null) {
            rutaLine.remove();
        }
        
        // Obtener ruta real usando Google Maps Directions API
        obtenerRutaReal();
        
        // Actualizar marcador de la empresa
        if (empresaMarker != null) {
            empresaMarker.setSnippet("Repartidor en ruta");
        }
    }
    
    private void obtenerRutaReal() {
        if (googleMapsApiKey == null || googleMapsApiKey.isEmpty()) {
            // Si no hay API key, dibujar línea recta como fallback
            dibujarRutaRecta();
            return;
        }
        
        // Formatear coordenadas para la API
        String origin = empresaLocation.latitude + "," + empresaLocation.longitude;
        String destination = clienteLocation.latitude + "," + clienteLocation.longitude;
        
        // Llamar a la API de Directions
        GoogleDirectionsService directionsService = GoogleDirectionsClient.getClient().create(GoogleDirectionsService.class);
        Call<DirectionsResponse> call = directionsService.getDirections(origin, destination, googleMapsApiKey);
        
        call.enqueue(new Callback<DirectionsResponse>() {
            @Override
            public void onResponse(Call<DirectionsResponse> call, Response<DirectionsResponse> response) {
                if (response.isSuccessful() && response.body() != null) {
                    DirectionsResponse directionsResponse = response.body();
                    if (directionsResponse.getStatus().equals("OK") && 
                        directionsResponse.getRoutes() != null && 
                        !directionsResponse.getRoutes().isEmpty()) {
                        
                        DirectionsResponse.Route route = directionsResponse.getRoutes().get(0);
                        if (route.getOverviewPolyline() != null) {
                            String encodedPolyline = route.getOverviewPolyline().getPoints();
                            
                            // Decodificar la polyline
                            List<LatLng> decodedPath = PolyUtil.decode(encodedPolyline);
                            rutaCompleta = decodedPath; // Guardar ruta completa para animación
                            
                            // Dibujar la ruta en el mapa
                            if (googleMap != null && !decodedPath.isEmpty()) {
                                // Remover línea anterior si existe
                                if (rutaLine != null) {
                                    rutaLine.remove();
                                }
                                
                                // Dibujar la ruta completa (en gris claro)
                                rutaLine = googleMap.addPolyline(new PolylineOptions()
                                        .addAll(decodedPath)
                                        .width(8f)
                                        .color(ContextCompat.getColor(requireContext(), android.R.color.darker_gray))
                                        .geodesic(false)); // false porque ya es una ruta real
                                
                                // Actualizar ETA y guardar duración real si está disponible
                                int duracionCalculada = 15; // Por defecto
                                if (route.getLegs() != null && !route.getLegs().isEmpty()) {
                                    DirectionsResponse.Leg leg = route.getLegs().get(0);
                                    if (leg.getDuration() != null) {
                                        String durationText = leg.getDuration().getText();
                                        tvEta.setText("ETA: " + durationText);
                                        // Guardar duración real en segundos y aplicar factor de velocidad
                                        int duracionReal = leg.getDuration().getValue();
                                        duracionCalculada = Math.max(3, (int)(duracionReal * VELOCIDAD_MOTO)); // Mínimo 3 segundos
                                        duracionRutaSegundos = duracionCalculada;
                                    }
                                }
                                
                                // Guardar ruta en el backend
                                guardarRutaEnBackend(encodedPolyline, duracionCalculada);
                            }
                        }
                    } else {
                        // Si la API falla, dibujar línea recta como fallback
                        dibujarRutaRecta();
                    }
                } else {
                    // Si hay error, dibujar línea recta como fallback
                    dibujarRutaRecta();
                }
            }
            
            @Override
            public void onFailure(Call<DirectionsResponse> call, Throwable t) {
                // Si hay error de conexión, dibujar línea recta como fallback
                dibujarRutaRecta();
            }
        });
    }
    
    private void dibujarRutaRecta() {
        // Fallback: dibujar línea recta si no se puede obtener la ruta real
        if (googleMap != null && empresaLocation != null && clienteLocation != null) {
            if (rutaLine != null) {
                rutaLine.remove();
            }
            
            // Crear ruta simple con puntos intermedios para animación suave
            rutaCompleta = new ArrayList<>();
            rutaCompleta.add(empresaLocation);
            rutaCompleta.add(clienteLocation);
            
            // Calcular duración estimada basada en distancia (asumiendo velocidad promedio de 30 km/h)
            float distancia = calcularDistancia(empresaLocation, clienteLocation);
            int duracionEstimada = Math.max(3, (int)(distancia / 8.33)); // 8.33 m/s = 30 km/h, mínimo 3 segundos
            duracionRutaSegundos = (int)(duracionEstimada * VELOCIDAD_MOTO); // Aplicar factor de velocidad
            
            rutaLine = googleMap.addPolyline(new PolylineOptions()
                    .add(empresaLocation, clienteLocation)
                    .width(8f)
                    .color(ContextCompat.getColor(requireContext(), android.R.color.darker_gray))
                    .geodesic(true));
            
            // Actualizar ETA con tiempo estimado
            int minutos = duracionRutaSegundos / 60;
            int segundos = duracionRutaSegundos % 60;
            String etaText = minutos > 0 ? 
                String.format("%d min %d seg", minutos, segundos) : 
                String.format("%d seg", segundos);
            tvEta.setText("ETA: " + etaText);
        }
    }
    
    private void marcarComoEntregado() {
        if (animacionCompletada && ESTADO_EN_RUTA.equals(pedidoStatus)) {
            detenerAnimacionMoto();
            actualizarEstado(ESTADO_ENTREGADO);
            actualizarEstadoEnBackend(ESTADO_ENTREGADO);
            Toast.makeText(getContext(), "¡Pedido entregado exitosamente! ✓", Toast.LENGTH_LONG).show();
        }
    }
    
    private void iniciarAnimacionMoto() {
        if (rutaCompleta == null || rutaCompleta.isEmpty() || googleMap == null) {
            return;
        }
        
        // Detener animación anterior si existe
        if (animacionHandler != null && animacionRunnable != null) {
            animacionHandler.removeCallbacks(animacionRunnable);
        }
        
        // Remover marcador anterior si existe
        if (motoMarker != null) {
            motoMarker.remove();
        }
        
        // Crear marcador de moto en el punto inicial
        LatLng puntoInicial = rutaCompleta.get(0);
        motoMarker = googleMap.addMarker(new MarkerOptions()
                .position(puntoInicial)
                .title("Repartidor")
                .snippet("En camino"));
        
        // Remover línea de ruta recorrida anterior si existe
        if (rutaRecorridaLine != null) {
            rutaRecorridaLine.remove();
        }
        
        // Inicializar lista de puntos recorridos
        List<LatLng> puntosRecorridos = new ArrayList<>();
        puntosRecorridos.add(puntoInicial);
        
        // Crear línea inicial vacía para la ruta recorrida
        rutaRecorridaLine = googleMap.addPolyline(new PolylineOptions()
                .width(10f)
                .color(ContextCompat.getColor(requireContext(), R.color.colorPrimary))
                .geodesic(false));
        
        // Calcular duración total y número de pasos basado en la duración real de la ruta
        final int duracionRutaMs = duracionRutaSegundos * 1000; // Convertir a milisegundos
        // Más pasos = animación más suave, pero más carga de procesamiento
        final int totalPasos = Math.max(30, Math.min(100, rutaCompleta.size() * 2)); // Entre 30 y 100 pasos
        final long intervalo = Math.max(50, duracionRutaMs / totalPasos); // Mínimo 50ms entre actualizaciones
        
        animacionHandler = new Handler(Looper.getMainLooper());
        final int[] pasoActual = {0};
        
        // Asegurar que el marcador existe antes de iniciar la animación
        if (motoMarker == null) {
            motoMarker = googleMap.addMarker(new MarkerOptions()
                    .position(puntoInicial)
                    .title("Repartidor")
                    .snippet("En camino"));
        }
        
        animacionRunnable = new Runnable() {
            @Override
            public void run() {
                if (pasoActual[0] >= totalPasos || motoMarker == null) {
                    // Animación completada - la moto llegó al destino
                    if (motoMarker != null) {
                        motoMarker.setPosition(rutaCompleta.get(rutaCompleta.size() - 1)); // Asegurar que esté en el destino
                        motoMarker.setSnippet("Llegó al destino");
                    }
                    
                    // Actualizar línea de ruta recorrida completa
                    if (rutaRecorridaLine != null && !puntosRecorridos.isEmpty()) {
                        puntosRecorridos.add(rutaCompleta.get(rutaCompleta.size() - 1));
                        rutaRecorridaLine.setPoints(puntosRecorridos);
                    }
                    
                    // Actualizar progreso al 100%
                    progressDelivery.setProgress(100);
                    
                    // Limpiar progreso guardado
                    limpiarProgresoGuardado();
                    
                    // Marcar animación como completada y cambiar estado a entregado
                    animacionCompletada = true;
                    marcarComoEntregado();
                    return;
                }
                
                // Calcular progreso (0.0 a 1.0)
                float progreso = (float) pasoActual[0] / totalPasos;
                
                // Guardar progreso cada 5 pasos para persistencia
                if (pasoActual[0] % 5 == 0) {
                    guardarProgresoMotoActual(progreso);
                }
                
                // Obtener posición actual en la ruta
                LatLng posicionActual = obtenerPosicionEnRuta(rutaCompleta, progreso);
                
                if (posicionActual != null) {
                    // Actualizar posición del marcador de moto
                    motoMarker.setPosition(posicionActual);
                    
                    // Agregar punto a la ruta recorrida
                    puntosRecorridos.add(posicionActual);
                    
                    // Actualizar línea de ruta recorrida
                    if (rutaRecorridaLine != null) {
                        rutaRecorridaLine.setPoints(puntosRecorridos);
                    }
                    
                    // Mover cámara para seguir la moto (solo cada 5 pasos para no sobrecargar)
                    if (pasoActual[0] % 5 == 0) {
                        googleMap.animateCamera(CameraUpdateFactory.newLatLng(posicionActual));
                    }
                    
                    // Actualizar progreso en la UI
                    int progressValue = 70 + (int)(progreso * 25); // De 70% a 95%
                    progressDelivery.setProgress(progressValue);
                }
                
                pasoActual[0]++;
                // Continuar la animación solo si el handler y el runnable siguen siendo válidos
                if (animacionHandler != null && animacionRunnable != null && motoMarker != null) {
                    animacionHandler.postDelayed(this, intervalo);
                }
            }
        };
        
        // Iniciar la animación
        if (motoMarker != null && intervalo > 0) {
            animacionHandler.postDelayed(animacionRunnable, intervalo);
            android.util.Log.d("Tracking", "Animación iniciada desde cero. Intervalo: " + intervalo + "ms, Total pasos: " + totalPasos);
        } else {
            android.util.Log.e("Tracking", "No se pudo iniciar animación desde cero. motoMarker: " + (motoMarker != null) + ", intervalo: " + intervalo);
        }
    }
    
    private LatLng obtenerPosicionEnRuta(List<LatLng> ruta, float progreso) {
        if (ruta == null || ruta.isEmpty()) {
            return null;
        }
        
        if (progreso <= 0) {
            return ruta.get(0);
        }
        
        if (progreso >= 1.0) {
            return ruta.get(ruta.size() - 1);
        }
        
        // Para rutas simples (2 puntos), interpolación directa
        if (ruta.size() == 2) {
            LatLng punto1 = ruta.get(0);
            LatLng punto2 = ruta.get(1);
            double lat = punto1.latitude + (punto2.latitude - punto1.latitude) * progreso;
            double lng = punto1.longitude + (punto2.longitude - punto1.longitude) * progreso;
            return new LatLng(lat, lng);
        }
        
        // Para rutas complejas, calcular basado en distancia
        // Calcular la distancia total de la ruta
        float distanciaTotal = 0;
        List<Float> distancias = new ArrayList<>();
        
        for (int i = 0; i < ruta.size() - 1; i++) {
            float distancia = calcularDistancia(ruta.get(i), ruta.get(i + 1));
            distancias.add(distancia);
            distanciaTotal += distancia;
        }
        
        if (distanciaTotal == 0) {
            return ruta.get(0);
        }
        
        // Calcular la distancia objetivo basada en el progreso
        float distanciaObjetivo = distanciaTotal * progreso;
        
        // Encontrar el segmento donde está la posición
        float distanciaAcumulada = 0;
        for (int i = 0; i < ruta.size() - 1; i++) {
            float distanciaSegmento = distancias.get(i);
            
            if (distanciaAcumulada + distanciaSegmento >= distanciaObjetivo) {
                // La posición está en este segmento
                float progresoEnSegmento = (distanciaObjetivo - distanciaAcumulada) / distanciaSegmento;
                
                // Interpolar entre los dos puntos del segmento
                LatLng punto1 = ruta.get(i);
                LatLng punto2 = ruta.get(i + 1);
                
                double lat = punto1.latitude + (punto2.latitude - punto1.latitude) * progresoEnSegmento;
                double lng = punto1.longitude + (punto2.longitude - punto1.longitude) * progresoEnSegmento;
                
                return new LatLng(lat, lng);
            }
            
            distanciaAcumulada += distanciaSegmento;
        }
        
        return ruta.get(ruta.size() - 1);
    }
    
    private float calcularDistancia(LatLng punto1, LatLng punto2) {
        float[] resultados = new float[1];
        android.location.Location.distanceBetween(
                punto1.latitude, punto1.longitude,
                punto2.latitude, punto2.longitude,
                resultados);
        return resultados[0];
    }

    private void iniciarSimulacion() {
        simulationHandler = new Handler(Looper.getMainLooper());
        simulationStep = 0;
        actualizarEstado(ESTADO_PREPARANDO);
        
        simulationRunnable = new Runnable() {
            @Override
            public void run() {
                simulationStep++;
                
                switch (simulationStep) {
                    case 1:
                        // Después de 5 segundos: Pendiente (empresa tiene listo el pedido)
                        actualizarEstado(ESTADO_PENDIENTE);
                        actualizarEstadoEnBackend(ESTADO_PENDIENTE);
                        simulationHandler.postDelayed(this, SIMULATION_DELAY_MS);
                        break;
                    case 2:
                        // Después de otros 5 segundos: En Ruta (repartidor recogió y está en camino)
                        actualizarEstado(ESTADO_EN_RUTA);
                        actualizarEstadoEnBackend(ESTADO_EN_RUTA);
                        animacionCompletada = false;
                        // Dibujar ruta si tenemos ambas ubicaciones
                        if (empresaLocation != null && clienteLocation != null) {
                            dibujarRuta();
                            // Iniciar animación de la moto después de que se dibuje la ruta
                            new Handler(Looper.getMainLooper()).postDelayed(() -> {
                                iniciarAnimacionMoto();
                            }, 500); // Pequeño delay para asegurar que la ruta esté dibujada
                        } else {
                            // Si no hay ruta, marcar como entregado inmediatamente
                            animacionCompletada = true;
                            marcarComoEntregado();
                        }
                        // No programar el siguiente paso aquí, se hará cuando la animación termine
                        break;
                }
            }
        };
        
        simulationHandler.postDelayed(simulationRunnable, SIMULATION_DELAY_MS);
    }
    
    private void continuarSimulacionDesdePendiente() {
        // Si el pedido ya está en "Pendiente", continuar directamente al paso 2 (En Ruta)
        simulationHandler = new Handler(Looper.getMainLooper());
        simulationStep = 1; // Ya pasamos el paso 1 (Preparando -> Pendiente)
        
        // Continuar directamente al paso 2 después de un pequeño delay
        simulationHandler.postDelayed(() -> {
            // Paso 2: En Ruta
            actualizarEstado(ESTADO_EN_RUTA);
            actualizarEstadoEnBackend(ESTADO_EN_RUTA);
            animacionCompletada = false;
            // Dibujar ruta si tenemos ambas ubicaciones
            if (empresaLocation != null && clienteLocation != null) {
                dibujarRuta();
                // Iniciar animación de la moto después de que se dibuje la ruta
                new Handler(Looper.getMainLooper()).postDelayed(() -> {
                    iniciarAnimacionMoto();
                }, 500);
            } else {
                // Si no hay ruta, marcar como entregado inmediatamente
                animacionCompletada = true;
                marcarComoEntregado();
            }
        }, 500); // Pequeño delay para asegurar que todo esté listo
    }

    private void detenerSimulacion() {
        if (simulationHandler != null && simulationRunnable != null) {
            simulationHandler.removeCallbacks(simulationRunnable);
        }
        detenerAnimacionMoto();
    }
    
    private void detenerAnimacionMoto() {
        if (animacionHandler != null && animacionRunnable != null) {
            animacionHandler.removeCallbacks(animacionRunnable);
        }
    }

    private void actualizarEstado(String estado) {
        pedidoStatus = estado;
        
        int progress;
        String eta;
        String statusText;
        
        switch (estado) {
            case ESTADO_PREPARANDO:
                progress = 10;
                eta = "La empresa está preparando tu pedido";
                statusText = "⏳ Preparando";
                break;
            case ESTADO_PENDIENTE:
                progress = 30;
                eta = "La empresa tiene listo tu pedido. Esperando repartidor...";
                statusText = "✅ Pendiente";
                break;
            case ESTADO_EN_RUTA:
                progress = 70;
                eta = "El repartidor recogió tu pedido y está en camino";
                statusText = "🚚 En Ruta";
                if (empresaLocation != null && clienteLocation != null) {
                    dibujarRuta();
                }
                break;
            case ESTADO_ENTREGADO:
                progress = 100;
                eta = "Pedido entregado";
                statusText = "✓ Entregado";
                break;
            default:
                progress = 0;
                eta = "Desconocido";
                statusText = "❓ " + estado;
        }
        
        progressDelivery.setProgress(progress);
        tvEta.setText(eta);
        tvStatus.setText(statusText);
        
        // Actualizar permisos del mapa según el estado
        actualizarPermisosMapa();
    }
    
    private void actualizarPermisosMapa() {
        if (googleMap == null) return;
        
        // Solo permitir clics en el mapa si el pedido está en "Preparando" o "Pendiente"
        if (ESTADO_PREPARANDO.equals(pedidoStatus) || ESTADO_PENDIENTE.equals(pedidoStatus)) {
            googleMap.setOnMapClickListener(this);
        } else {
            // Deshabilitar clics cuando está "En Ruta" o "Entregado"
            googleMap.setOnMapClickListener(null);
        }
    }

    private void actualizarEstadoEnBackend(String nuevoEstado) {
        if (pedidoId == null || pedidoId.equals("N/A")) {
            return;
        }

        // Mapear estado de la app al estado del backend
        String estadoBackend = mapearEstadoABackend(nuevoEstado);
        
        // Si el estado cambia a "En Ruta", guardar timestamp local
        if (ESTADO_EN_RUTA.equals(nuevoEstado)) {
            SharedPreferences prefs = requireActivity().getSharedPreferences("app_prefs", Context.MODE_PRIVATE);
            prefs.edit().putLong("pedido_" + pedidoId + "_en_ruta_timestamp", System.currentTimeMillis()).apply();
        }
        
        // Ejecutar actualización en hilo de fondo
        getBackgroundExecutor().execute(() -> {
            try {
                ApiService apiService = ApiClient.getClient().create(ApiService.class);
                UpdateEstadoRequest request = new UpdateEstadoRequest(estadoBackend);
                Call<Pedido> call = apiService.updatePedidoEstado(pedidoId, request);

                // Ejecutar la llamada de forma síncrona en el hilo de fondo
                Response<Pedido> response = call.execute();
                
                // Procesar respuesta en el hilo principal
                new Handler(Looper.getMainLooper()).post(() -> {
                    if (response.isSuccessful() && response.body() != null) {
                        // Estado actualizado exitosamente en el backend
                        Pedido pedidoActualizado = response.body();
                        android.util.Log.d("Tracking", "Estado actualizado en backend: " + estadoBackend);
                        
                        // Verificar que el estado se guardó correctamente
                        String estadoGuardado = pedidoActualizado.getEstado();
                        if (estadoGuardado != null && estadoGuardado.equals(estadoBackend)) {
                            android.util.Log.d("Tracking", "Estado confirmado en backend: " + estadoGuardado);
                        } else {
                            android.util.Log.w("Tracking", "Estado no coincide. Esperado: " + estadoBackend + ", Obtenido: " + estadoGuardado);
                        }
                    } else {
                        android.util.Log.e("Tracking", "Error al actualizar estado: " + (response.message() != null ? response.message() : "Unknown error"));
                        // Reintentar una vez después de 2 segundos
                        new Handler(Looper.getMainLooper()).postDelayed(() -> {
                            reintentarActualizarEstado(nuevoEstado, estadoBackend, 1);
                        }, 2000);
                    }
                });
            } catch (Exception e) {
                android.util.Log.e("Tracking", "Error de conexión al actualizar estado: " + e.getMessage());
                // Reintentar una vez después de 2 segundos
                new Handler(Looper.getMainLooper()).postDelayed(() -> {
                    reintentarActualizarEstado(nuevoEstado, estadoBackend, 1);
                }, 2000);
            }
        });
    }
    
    private void reintentarActualizarEstado(String nuevoEstado, String estadoBackend, int intento) {
        if (intento > 3) {
            android.util.Log.e("Tracking", "No se pudo actualizar el estado después de 3 intentos");
            return;
        }
        
        getBackgroundExecutor().execute(() -> {
            try {
                ApiService apiService = ApiClient.getClient().create(ApiService.class);
                UpdateEstadoRequest request = new UpdateEstadoRequest(estadoBackend);
                Call<Pedido> call = apiService.updatePedidoEstado(pedidoId, request);
                Response<Pedido> response = call.execute();
                
                new Handler(Looper.getMainLooper()).post(() -> {
                    if (response.isSuccessful() && response.body() != null) {
                        android.util.Log.d("Tracking", "Estado actualizado en backend (reintento " + intento + "): " + estadoBackend);
                    } else {
                        android.util.Log.e("Tracking", "Error en reintento " + intento + ": " + (response.message() != null ? response.message() : "Unknown error"));
                    }
                });
            } catch (Exception e) {
                android.util.Log.e("Tracking", "Error en reintento " + intento + ": " + e.getMessage());
            }
        });
    }

    @Override
    public void onPause() {
        super.onPause();
        guardarProgresoMoto();
    }
    
    @Override
    public void onDestroyView() {
        super.onDestroyView();
        guardarProgresoMoto();
        detenerSimulacion();
        if (backgroundExecutor != null) {
            backgroundExecutor.shutdown();
        }
    }
    
    private void guardarProgresoMoto() {
        if (pedidoId == null || pedidoId.equals("N/A")) {
            return;
        }
        
        // Solo guardar si el pedido está en ruta
        if (!ESTADO_EN_RUTA.equals(pedidoStatus) && !ESTADO_ENTREGADO.equals(pedidoStatus)) {
            return;
        }
        
        SharedPreferences prefs = requireActivity().getSharedPreferences("app_prefs", Context.MODE_PRIVATE);
        SharedPreferences.Editor editor = prefs.edit();
        
        // Guardar timestamp de inicio de ruta si existe
        long timestampLocal = prefs.getLong("pedido_" + pedidoId + "_en_ruta_timestamp", 0);
        if (timestampLocal > 0 && duracionRutaSegundos > 0) {
            // Calcular progreso actual basado en tiempo
            long tiempoActual = System.currentTimeMillis();
            long tiempoTranscurrido = (tiempoActual - timestampLocal) / 1000; // en segundos
            float progreso = (float) tiempoTranscurrido / duracionRutaSegundos;
            
            // Limitar progreso entre 0 y 1
            if (progreso < 0) progreso = 0;
            if (progreso > 1) progreso = 1;
            
            // Guardar progreso
            editor.putFloat("pedido_" + pedidoId + "_progreso_moto", progreso);
            editor.putLong("pedido_" + pedidoId + "_ultima_actualizacion", tiempoActual);
            
            // Si la moto tiene una posición actual, guardarla también
            if (motoMarker != null && motoMarker.getPosition() != null) {
                LatLng posicion = motoMarker.getPosition();
                editor.putFloat("pedido_" + pedidoId + "_moto_lat", (float) posicion.latitude);
                editor.putFloat("pedido_" + pedidoId + "_moto_lng", (float) posicion.longitude);
            }
            
            editor.apply();
            android.util.Log.d("Tracking", "Progreso guardado: " + progreso);
        }
    }
    
    private void guardarProgresoMotoActual(float progreso) {
        if (pedidoId == null || pedidoId.equals("N/A")) {
            return;
        }
        
        SharedPreferences prefs = requireActivity().getSharedPreferences("app_prefs", Context.MODE_PRIVATE);
        SharedPreferences.Editor editor = prefs.edit();
        
        long tiempoActual = System.currentTimeMillis();
        editor.putFloat("pedido_" + pedidoId + "_progreso_moto", progreso);
        editor.putLong("pedido_" + pedidoId + "_ultima_actualizacion", tiempoActual);
        
        // Si la moto tiene una posición actual, guardarla también
        if (motoMarker != null && motoMarker.getPosition() != null) {
            LatLng posicion = motoMarker.getPosition();
            editor.putFloat("pedido_" + pedidoId + "_moto_lat", (float) posicion.latitude);
            editor.putFloat("pedido_" + pedidoId + "_moto_lng", (float) posicion.longitude);
        }
        
        editor.apply();
    }
    
    private void limpiarProgresoGuardado() {
        if (pedidoId == null || pedidoId.equals("N/A")) {
            return;
        }
        
        SharedPreferences prefs = requireActivity().getSharedPreferences("app_prefs", Context.MODE_PRIVATE);
        SharedPreferences.Editor editor = prefs.edit();
        editor.remove("pedido_" + pedidoId + "_progreso_moto");
        editor.remove("pedido_" + pedidoId + "_ultima_actualizacion");
        editor.remove("pedido_" + pedidoId + "_moto_lat");
        editor.remove("pedido_" + pedidoId + "_moto_lng");
        editor.apply();
    }
    
    private void guardarRutaEnBackend(String encodedPolyline, int duracionSegundos) {
        if (pedidoId == null || pedidoId.equals("N/A")) {
            return;
        }
        
        getBackgroundExecutor().execute(() -> {
            try {
                ApiService apiService = ApiClient.getClient().create(ApiService.class);
                UpdateRepartidorRequest request = new UpdateRepartidorRequest(
                    null, // latitud - no actualizar aún
                    null, // longitud - no actualizar aún
                    null, // progreso - no actualizar aún
                    encodedPolyline, // ruta geometry
                    duracionSegundos // duración
                );
                Call<Pedido> call = apiService.updateRepartidorPosicion(pedidoId, request);
                Response<Pedido> response = call.execute();
                
                if (response.isSuccessful()) {
                    android.util.Log.d("Tracking", "Ruta guardada en backend");
                } else {
                    android.util.Log.e("Tracking", "Error al guardar ruta: " + (response.message() != null ? response.message() : "Unknown error"));
                }
            } catch (Exception e) {
                android.util.Log.e("Tracking", "Error al guardar ruta en backend: " + e.getMessage());
            }
        });
    }
    
    private void actualizarPosicionRepartidorEnBackend(double latitud, double longitud, double progreso) {
        if (pedidoId == null || pedidoId.equals("N/A")) {
            return;
        }
        
        getBackgroundExecutor().execute(() -> {
            try {
                ApiService apiService = ApiClient.getClient().create(ApiService.class);
                UpdateRepartidorRequest request = new UpdateRepartidorRequest(
                    latitud,
                    longitud,
                    progreso,
                    null, // ruta geometry - no actualizar
                    null  // duración - no actualizar
                );
                Call<Pedido> call = apiService.updateRepartidorPosicion(pedidoId, request);
                Response<Pedido> response = call.execute();
                
                if (response.isSuccessful()) {
                    android.util.Log.d("Tracking", "Posición del repartidor actualizada en backend");
                } else {
                    android.util.Log.e("Tracking", "Error al actualizar posición: " + (response.message() != null ? response.message() : "Unknown error"));
                }
            } catch (Exception e) {
                android.util.Log.e("Tracking", "Error al actualizar posición en backend: " + e.getMessage());
            }
        });
    }
    
    private ExecutorService getBackgroundExecutor() {
        if (backgroundExecutor == null || backgroundExecutor.isShutdown()) {
            backgroundExecutor = Executors.newSingleThreadExecutor();
        }
        return backgroundExecutor;
    }
}
