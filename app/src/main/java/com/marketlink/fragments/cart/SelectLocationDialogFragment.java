package com.marketlink.fragments.cart;

import android.Manifest;
import android.content.pm.PackageManager;
import android.location.Geocoder;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.DialogFragment;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationRequest;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;
import com.google.android.gms.location.CurrentLocationRequest;
import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.Marker;
import com.google.android.gms.maps.model.MarkerOptions;
import com.google.android.material.button.MaterialButton;
import com.marketlink.R;

import java.io.IOException;
import java.util.Locale;

public class SelectLocationDialogFragment extends DialogFragment implements OnMapReadyCallback, GoogleMap.OnMapClickListener {

    public interface OnLocationSelectedListener {
        void onLocationSelected(LatLng location, String address);
    }

    private GoogleMap googleMap;
    private FusedLocationProviderClient fusedLocationClient;
    private Marker locationMarker;
    private LatLng selectedLocation;
    private String selectedAddress;
    
    private TextView tvSelectedLocation;
    private MaterialButton btnConfirmLocation;
    private MaterialButton btnUseCurrentLocation;
    
    private OnLocationSelectedListener listener;

    public static SelectLocationDialogFragment newInstance() {
        return new SelectLocationDialogFragment();
    }

    public void setOnLocationSelectedListener(OnLocationSelectedListener listener) {
        this.listener = listener;
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setStyle(DialogFragment.STYLE_NORMAL, R.style.FullScreenDialogStyle);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.dialog_select_location, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        tvSelectedLocation = view.findViewById(R.id.tv_selected_location);
        btnConfirmLocation = view.findViewById(R.id.btn_confirm_location);
        btnUseCurrentLocation = view.findViewById(R.id.btn_use_current_location);

        fusedLocationClient = LocationServices.getFusedLocationProviderClient(requireActivity());

        // Setup Google Maps
        SupportMapFragment mapFragment = (SupportMapFragment) getChildFragmentManager().findFragmentById(R.id.map_fragment);
        if (mapFragment != null) {
            mapFragment.getMapAsync(this);
        }

        btnUseCurrentLocation.setOnClickListener(v -> obtenerUbicacionActual());

        btnConfirmLocation.setOnClickListener(v -> {
            if (selectedLocation != null && listener != null) {
                listener.onLocationSelected(selectedLocation, selectedAddress != null ? selectedAddress : "Ubicación seleccionada");
                dismiss();
            } else {
                Toast.makeText(getContext(), "Por favor selecciona una ubicación", Toast.LENGTH_SHORT).show();
            }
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
                    1001);
        }
        
        googleMap.getUiSettings().setZoomControlsEnabled(true);
        googleMap.getUiSettings().setCompassEnabled(true);
        googleMap.setOnMapClickListener(this);
        
        // Establecer ubicación por defecto en Bolivia (La Paz) si no se puede obtener GPS
        LatLng boliviaDefault = new LatLng(-16.5000, -68.1500); // La Paz, Bolivia
        googleMap.moveCamera(CameraUpdateFactory.newLatLngZoom(boliviaDefault, 12f));
        
        // Intentar obtener ubicación actual
        obtenerUbicacionActual();
    }

    @Override
    public void onMapClick(LatLng point) {
        establecerUbicacion(point);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == 1001) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                if (googleMap != null) {
                    googleMap.setMyLocationEnabled(true);
                    googleMap.getUiSettings().setMyLocationButtonEnabled(true);
                }
                solicitarUbicacionActualizada();
            }
        }
    }

    private void obtenerUbicacionActual() {
        if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            // Si no hay permiso, usar ubicación por defecto en Bolivia
            LatLng boliviaDefault = new LatLng(-16.5000, -68.1500); // La Paz, Bolivia
            establecerUbicacion(boliviaDefault);
            Toast.makeText(getContext(), "Se necesita permiso de ubicación. Usando ubicación por defecto en Bolivia", Toast.LENGTH_LONG).show();
            return;
        }

        // Primero intentar obtener la última ubicación conocida
        fusedLocationClient.getLastLocation().addOnSuccessListener(location -> {
            if (location != null) {
                LatLng ubicacion = new LatLng(location.getLatitude(), location.getLongitude());
                establecerUbicacion(ubicacion);
            } else {
                // Si no hay última ubicación, solicitar una actualización
                solicitarUbicacionActualizada();
            }
        });
    }
    
    private void solicitarUbicacionActualizada() {
        if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            // Si no hay permiso, usar ubicación por defecto en Bolivia
            LatLng boliviaDefault = new LatLng(-16.5000, -68.1500); // La Paz, Bolivia
            establecerUbicacion(boliviaDefault);
            return;
        }

        // Crear CurrentLocationRequest para obtener ubicación actualizada
        CurrentLocationRequest currentLocationRequest = new CurrentLocationRequest.Builder()
                .setPriority(Priority.PRIORITY_HIGH_ACCURACY)
                .setDurationMillis(10000)
                .setMaxUpdateAgeMillis(5000)
                .build();

        fusedLocationClient.getCurrentLocation(currentLocationRequest, null)
                .addOnSuccessListener(location -> {
                    if (location != null) {
                        LatLng ubicacion = new LatLng(location.getLatitude(), location.getLongitude());
                        establecerUbicacion(ubicacion);
                    } else {
                        // Si aún no se puede obtener, usar ubicación por defecto en Bolivia
                        LatLng boliviaDefault = new LatLng(-16.5000, -68.1500); // La Paz, Bolivia
                        establecerUbicacion(boliviaDefault);
                        Toast.makeText(getContext(), "No se pudo obtener tu ubicación GPS. Usando ubicación por defecto en Bolivia", Toast.LENGTH_LONG).show();
                    }
                })
                .addOnFailureListener(e -> {
                    // Si falla, usar ubicación por defecto en Bolivia
                    LatLng boliviaDefault = new LatLng(-16.5000, -68.1500); // La Paz, Bolivia
                    establecerUbicacion(boliviaDefault);
                    android.util.Log.e("SelectLocationDialog", "Error al obtener ubicación: " + e.getMessage());
                });
    }

    private void establecerUbicacion(LatLng ubicacion) {
        selectedLocation = ubicacion;
        
        // Remover marcador anterior
        if (locationMarker != null) {
            locationMarker.remove();
        }
        
        // Agregar nuevo marcador
        if (googleMap != null) {
            locationMarker = googleMap.addMarker(new MarkerOptions()
                    .position(selectedLocation)
                    .title("Ubicación de entrega"));
            
            googleMap.moveCamera(CameraUpdateFactory.newLatLngZoom(selectedLocation, 15f));
            
            // Obtener dirección
            obtenerDireccion(selectedLocation);
            
            // Habilitar botón de confirmar
            btnConfirmLocation.setEnabled(true);
        }
    }

    private void obtenerDireccion(LatLng location) {
        Geocoder geocoder = new Geocoder(requireContext(), Locale.getDefault());
        try {
            java.util.List<android.location.Address> addresses = geocoder.getFromLocation(
                    location.latitude, location.longitude, 1);
            
            if (addresses != null && !addresses.isEmpty()) {
                android.location.Address address = addresses.get(0);
                StringBuilder addressString = new StringBuilder();
                
                for (int i = 0; i <= address.getMaxAddressLineIndex(); i++) {
                    if (i > 0) addressString.append(", ");
                    addressString.append(address.getAddressLine(i));
                }
                
                selectedAddress = addressString.toString();
                tvSelectedLocation.setText(selectedAddress);
            } else {
                selectedAddress = String.format(Locale.getDefault(), "%.6f, %.6f", 
                        location.latitude, location.longitude);
                tvSelectedLocation.setText(selectedAddress);
            }
        } catch (IOException e) {
            selectedAddress = String.format(Locale.getDefault(), "%.6f, %.6f", 
                    location.latitude, location.longitude);
            tvSelectedLocation.setText(selectedAddress);
        }
    }
}

