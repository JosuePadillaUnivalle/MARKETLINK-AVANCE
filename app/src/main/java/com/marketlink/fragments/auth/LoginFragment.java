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

public class LoginFragment extends Fragment {

    public LoginFragment() {
        // Required empty public constructor
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container,
            Bundle savedInstanceState) {
        // Inflate the layout for this fragment
        return inflater.inflate(R.layout.fragment_login, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        TextInputEditText etEmail = view.findViewById(R.id.et_email);
        TextInputEditText etPassword = view.findViewById(R.id.et_password);
        MaterialButton btnLogin = view.findViewById(R.id.btn_login);

        btnLogin.setOnClickListener(v -> {
            String email = etEmail.getText().toString();
            String password = etPassword.getText().toString();

            if (email.isEmpty() || password.isEmpty()) {
                Toast.makeText(getContext(), "Por favor complete todos los campos", Toast.LENGTH_SHORT).show();
            } else {
                // Real Login with Retrofit
                performLogin(email, password, view);
            }
        });

        // Navegar a la pantalla de registro de usuario
        view.findViewById(R.id.btn_register_usuario).setOnClickListener(v -> {
            Navigation.findNavController(view).navigate(R.id.action_loginFragment_to_registerUsuarioFragment);
        });

        // Navegar a la pantalla de registro de empresa
        view.findViewById(R.id.btn_register_empresa).setOnClickListener(v -> {
            Navigation.findNavController(view).navigate(R.id.action_loginFragment_to_registerEmpresaFragment);
        });
    }

    private void performLogin(String email, String password, View view) {
        com.marketlink.network.ApiService apiService = com.marketlink.network.ApiClient.getClient()
                .create(com.marketlink.network.ApiService.class);
        com.marketlink.models.LoginRequest loginRequest = new com.marketlink.models.LoginRequest(email, password);

        retrofit2.Call<com.marketlink.models.AuthResponse> call = apiService.login(loginRequest);
        call.enqueue(new retrofit2.Callback<com.marketlink.models.AuthResponse>() {
            @Override
            public void onResponse(retrofit2.Call<com.marketlink.models.AuthResponse> call,
                    retrofit2.Response<com.marketlink.models.AuthResponse> response) {
                // Verificar que el fragment esté adjunto antes de continuar
                if (!isAdded() || getActivity() == null || getContext() == null) {
                    return;
                }

                if (response.isSuccessful() && response.body() != null) {
                    com.marketlink.models.AuthResponse authResponse = response.body();

                    // Guardar token y datos del usuario
                    SharedPreferences prefs = getActivity().getSharedPreferences("app_prefs", Context.MODE_PRIVATE);
                    SharedPreferences.Editor editor = prefs.edit();
                    editor.putString("auth_token", authResponse.getToken());
                    editor.putString("user_id", authResponse.getUsuarioId());
                    editor.putString("user_email", authResponse.getEmail());
                    editor.putString("user_name", authResponse.getNombre());
                    editor.putString("user_tipo", authResponse.getRol());
                    editor.putBoolean("is_logged_in", true);
                    editor.apply();

                    Toast.makeText(getContext(), "Bienvenido " + authResponse.getNombre(), Toast.LENGTH_SHORT).show();

                    // Navigate según el tipo de usuario
                    String rol = authResponse.getRol();
                    if (view != null && isAdded()) {
                        if ("Cliente".equals(rol)) {
                            Navigation.findNavController(view).navigate(R.id.action_loginFragment_to_homeFragment);
                        } else {
                            Navigation.findNavController(view).navigate(R.id.action_loginFragment_to_dashboardFragment);
                        }
                    }
                } else {
                    if (getContext() != null) {
                        String errorMessage = "Login fallido";
                        if (response.code() == 401) {
                            errorMessage = "Credenciales incorrectas";
                        } else if (response.code() == 404) {
                            errorMessage = "Usuario no encontrado";
                        } else if (response.code() >= 500) {
                            errorMessage = "Error del servidor. Intenta más tarde";
                        } else {
                            try {
                                if (response.errorBody() != null) {
                                    String errorBody = response.errorBody().string();
                                    if (!errorBody.isEmpty()) {
                                        errorMessage = "Error: " + errorBody;
                                    }
                                }
                            } catch (Exception e) {
                                errorMessage = "Error: " + response.message() + " (Código: " + response.code() + ")";
                            }
                        }
                        Toast.makeText(getContext(), errorMessage, Toast.LENGTH_LONG).show();
                        android.util.Log.e("LoginFragment", "Login failed - Code: " + response.code() + ", Message: " + response.message());
                    }
                }
            }

            @Override
            public void onFailure(retrofit2.Call<com.marketlink.models.AuthResponse> call, Throwable t) {
                // Verificar que el fragment esté adjunto antes de mostrar el error
                if (isAdded() && getContext() != null) {
                    String errorMsg = "Error de conexión";
                    if (t != null) {
                        String message = t.getMessage();
                        if (message != null) {
                            if (message.contains("Unable to resolve host") || message.contains("No address associated with hostname")) {
                                errorMsg = "Sin conexión a internet. Verifica tu conexión";
                            } else if (message.contains("timeout") || message.contains("SocketTimeoutException")) {
                                errorMsg = "El servidor está tardando mucho en responder. Intenta nuevamente";
                            } else if (message.contains("Connection refused") || message.contains("Failed to connect")) {
                                errorMsg = "No se pudo conectar al servidor. Verifica tu conexión";
                            } else if (message.contains("SSL") || message.contains("certificate")) {
                                errorMsg = "Error de seguridad en la conexión";
                            } else {
                                errorMsg = "Error de conexión: " + message;
                            }
                        } else {
                            errorMsg = "Error desconocido de conexión";
                        }
                    }
                    Toast.makeText(getContext(), errorMsg, Toast.LENGTH_LONG).show();
                    android.util.Log.e("LoginFragment", "Login connection error: " + (t != null ? t.getMessage() : "Unknown"), t);
                }
            }
        });
    }
}
