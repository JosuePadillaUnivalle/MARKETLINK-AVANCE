package com.marketlink.fragments.auth;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.marketlink.R;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

public class RegisterUsuarioFragment extends Fragment {

    private TextInputEditText etNombreCompleto;
    private TextInputEditText etEmail;
    private TextInputEditText etTelefono;
    private TextInputEditText etPassword;
    private TextInputEditText etConfirmPassword;
    private AutoCompleteTextView actvCiudad;
    private TextInputEditText etDireccionCliente;
    private MaterialButton btnRegister;
    private List<com.marketlink.models.Ciudad> ciudades = new ArrayList<>();
    private String ciudadIdSeleccionada = null;

    public RegisterUsuarioFragment() {
        // Required empty public constructor
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container,
            Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_register_usuario, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        // Inicializar vistas
        etNombreCompleto = view.findViewById(R.id.et_nombre_completo);
        etEmail = view.findViewById(R.id.et_email);
        etTelefono = view.findViewById(R.id.et_telefono);
        etPassword = view.findViewById(R.id.et_password);
        etConfirmPassword = view.findViewById(R.id.et_confirm_password);
        actvCiudad = view.findViewById(R.id.actv_ciudad);
        etDireccionCliente = view.findViewById(R.id.et_direccion_cliente);
        btnRegister = view.findViewById(R.id.btn_register);
        
        // Cargar ciudades
        cargarCiudades();

        // Manejar click del botón de registro
        btnRegister.setOnClickListener(v -> {
            if (validarFormulario()) {
                registrarUsuario();
            }
        });

        // Navegar de vuelta al login
        view.findViewById(R.id.tv_login).setOnClickListener(v -> {
            Navigation.findNavController(view).navigateUp();
        });
    }

    private boolean validarFormulario() {
        String nombreCompleto = etNombreCompleto.getText().toString().trim();
        String email = etEmail.getText().toString().trim();
        String telefono = etTelefono.getText().toString().trim();
        String password = etPassword.getText().toString();
        String confirmPassword = etConfirmPassword.getText().toString();

        if (nombreCompleto.isEmpty()) {
            etNombreCompleto.setError("Ingrese su nombre completo");
            etNombreCompleto.requestFocus();
            return false;
        }

        if (email.isEmpty() || !android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            etEmail.setError("Ingrese un email válido");
            etEmail.requestFocus();
            return false;
        }

        if (telefono.isEmpty()) {
            etTelefono.setError("Ingrese su teléfono");
            etTelefono.requestFocus();
            return false;
        }

        if (password.isEmpty() || password.length() < 6) {
            etPassword.setError("La contraseña debe tener al menos 6 caracteres");
            etPassword.requestFocus();
            return false;
        }

        if (!password.equals(confirmPassword)) {
            etConfirmPassword.setError("Las contraseñas no coinciden");
            etConfirmPassword.requestFocus();
            return false;
        }

        if (ciudadIdSeleccionada == null || ciudadIdSeleccionada.isEmpty()) {
            Toast.makeText(getContext(), "Debe seleccionar una ciudad", Toast.LENGTH_SHORT).show();
            if (actvCiudad != null) {
                actvCiudad.requestFocus();
            }
            return false;
        }

        return true;
    }

    private void registrarUsuario() {
        String nombreCompleto = etNombreCompleto.getText().toString().trim();
        String email = etEmail.getText().toString().trim();
        String telefono = etTelefono.getText().toString().trim();
        String password = etPassword.getText().toString();

        String nombre = nombreCompleto;
        String apellido = "";

        if (nombreCompleto.contains(" ")) {
            int lastSpaceIndex = nombreCompleto.lastIndexOf(" ");
            nombre = nombreCompleto.substring(0, lastSpaceIndex);
            apellido = nombreCompleto.substring(lastSpaceIndex + 1);
        }

        String direccionCliente = etDireccionCliente.getText() != null ? 
            etDireccionCliente.getText().toString().trim() : null;

        com.marketlink.network.ApiService apiService = com.marketlink.network.ApiClient.getClient()
                .create(com.marketlink.network.ApiService.class);

        com.marketlink.models.RegistroRequest registroRequest = 
            new com.marketlink.models.RegistroRequest(
                email, password, nombre, apellido, telefono, "Cliente", 
                ciudadIdSeleccionada, direccionCliente);
        
        retrofit2.Call<com.marketlink.models.AuthResponse> call = apiService.registro(registroRequest);
        
        call.enqueue(new retrofit2.Callback<com.marketlink.models.AuthResponse>() {
            @Override
            public void onResponse(retrofit2.Call<com.marketlink.models.AuthResponse> call,
                    retrofit2.Response<com.marketlink.models.AuthResponse> response) {
                if (!isAdded() || getActivity() == null || getContext() == null) {
                    return;
                }

                if (response.isSuccessful() && response.body() != null) {
                    com.marketlink.models.AuthResponse authResponse = response.body();

                    SharedPreferences prefs = getActivity().getSharedPreferences("app_prefs", Context.MODE_PRIVATE);
                    SharedPreferences.Editor editor = prefs.edit();
                    editor.putString("auth_token", authResponse.getToken());
                    editor.putString("user_id", authResponse.getUsuarioId());
                    editor.putString("user_email", authResponse.getEmail());
                    editor.putString("user_name", authResponse.getNombre());
                    editor.putString("user_tipo", authResponse.getRol());
                    editor.putBoolean("is_logged_in", true);
                    editor.apply();

                    Toast.makeText(getContext(),
                            "¡Registro exitoso!",
                            Toast.LENGTH_LONG).show();

                    View view = getView();
                    if (view != null && isAdded()) {
                        Navigation.findNavController(view)
                                .navigate(R.id.action_registerUsuarioFragment_to_homeFragment);
                    }
                } else {
                    String errorMessage = "Registro fallido";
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
                    if (getContext() != null) {
                        Toast.makeText(getContext(), errorMessage, Toast.LENGTH_LONG).show();
                    }
                }
            }

            @Override
            public void onFailure(retrofit2.Call<com.marketlink.models.AuthResponse> call, Throwable t) {
                if (isAdded() && getContext() != null) {
                    Toast.makeText(getContext(), "Error de conexión: " + t.getMessage(), Toast.LENGTH_SHORT).show();
                }
            }
        });
    }

    private void cargarCiudades() {
        com.marketlink.network.ApiService apiService = com.marketlink.network.ApiClient.getClient()
                .create(com.marketlink.network.ApiService.class);
        
        retrofit2.Call<List<com.marketlink.models.Ciudad>> call = apiService.getCiudades();
        call.enqueue(new retrofit2.Callback<List<com.marketlink.models.Ciudad>>() {
            @Override
            public void onResponse(retrofit2.Call<List<com.marketlink.models.Ciudad>> call,
                    retrofit2.Response<List<com.marketlink.models.Ciudad>> response) {
                if (!isAdded() || getContext() == null || actvCiudad == null) {
                    return;
                }

                if (response.isSuccessful() && response.body() != null) {
                    ciudades = response.body();
                    ciudades = ciudades.stream()
                        .filter(c -> c.getActiva() != null && c.getActiva())
                        .collect(Collectors.toList());
                    
                    List<String> nombresCiudades = new ArrayList<>();
                    for (com.marketlink.models.Ciudad ciudad : ciudades) {
                        nombresCiudades.add(ciudad.getNombre());
                    }
                    
                    ArrayAdapter<String> adapter = new ArrayAdapter<>(
                        getContext(),
                        android.R.layout.simple_dropdown_item_1line,
                        nombresCiudades
                    );
                    actvCiudad.setAdapter(adapter);
                    
                    actvCiudad.setOnItemClickListener((parent, view, position, id) -> {
                        String nombreCiudad = (String) parent.getItemAtPosition(position);
                        ciudadIdSeleccionada = ciudades.stream()
                            .filter(c -> c.getNombre().equals(nombreCiudad))
                            .findFirst()
                            .map(com.marketlink.models.Ciudad::getId)
                            .orElse(null);
                    });
                }
            }

            @Override
            public void onFailure(retrofit2.Call<List<com.marketlink.models.Ciudad>> call, Throwable t) {
                if (isAdded() && getContext() != null) {
                    Toast.makeText(getContext(), "Error al cargar ciudades: " + t.getMessage(), 
                        Toast.LENGTH_SHORT).show();
                }
            }
        });
    }
}

