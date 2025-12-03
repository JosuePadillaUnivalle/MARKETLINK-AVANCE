package com.marketlink.fragments.auth;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.marketlink.R;

public class RegisterEmpresaFragment extends Fragment {

    private TextInputEditText etNombreCompleto;
    private TextInputEditText etEmail;
    private TextInputEditText etTelefono;
    private TextInputEditText etPassword;
    private TextInputEditText etConfirmPassword;
    private TextInputEditText etRazonSocial;
    private TextInputEditText etNit;
    private TextInputEditText etDireccion;
    private MaterialButton btnRegister;

    public RegisterEmpresaFragment() {
        // Required empty public constructor
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container,
            Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_register_empresa, container, false);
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
        etRazonSocial = view.findViewById(R.id.et_razon_social);
        etNit = view.findViewById(R.id.et_nit);
        etDireccion = view.findViewById(R.id.et_direccion);
        btnRegister = view.findViewById(R.id.btn_register);

        // Manejar click del botón de registro
        btnRegister.setOnClickListener(v -> {
            if (validarFormulario()) {
                registrarEmpresa();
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
        String razonSocial = etRazonSocial.getText().toString().trim();
        String nit = etNit.getText().toString().trim();
        String direccion = etDireccion.getText().toString().trim();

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

        if (razonSocial.isEmpty()) {
            etRazonSocial.setError("Ingrese la razón social");
            etRazonSocial.requestFocus();
            return false;
        }

        if (nit.isEmpty()) {
            etNit.setError("Ingrese el NIT");
            etNit.requestFocus();
            return false;
        }

        if (direccion.isEmpty()) {
            etDireccion.setError("Ingrese la dirección");
            etDireccion.requestFocus();
            return false;
        }

        return true;
    }

    private void registrarEmpresa() {
        String nombreCompleto = etNombreCompleto.getText().toString().trim();
        String email = etEmail.getText().toString().trim();
        String telefono = etTelefono.getText().toString().trim();
        String password = etPassword.getText().toString();
        String razonSocial = etRazonSocial.getText().toString().trim();
        String nit = etNit.getText().toString().trim();
        String direccion = etDireccion.getText().toString().trim();

        String nombre = nombreCompleto;
        String apellido = "";

        if (nombreCompleto.contains(" ")) {
            int lastSpaceIndex = nombreCompleto.lastIndexOf(" ");
            nombre = nombreCompleto.substring(0, lastSpaceIndex);
            apellido = nombreCompleto.substring(lastSpaceIndex + 1);
        }

        com.marketlink.network.ApiService apiService = com.marketlink.network.ApiClient.getClient()
                .create(com.marketlink.network.ApiService.class);

        com.marketlink.models.RegistroEmpresaRequest registroEmpresaRequest = 
            new com.marketlink.models.RegistroEmpresaRequest(
                email, password, nombre, apellido, telefono, razonSocial, nit, direccion);
        
        retrofit2.Call<com.marketlink.models.AuthResponse> call = apiService.registroEmpresa(registroEmpresaRequest);
        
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
                                .navigate(R.id.action_registerEmpresaFragment_to_dashboardFragment);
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
}

