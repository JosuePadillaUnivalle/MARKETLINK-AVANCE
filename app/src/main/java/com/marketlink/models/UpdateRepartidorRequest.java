package com.marketlink.models;

public class UpdateRepartidorRequest {
    private Double latitud;
    private Double longitud;
    private Double progresoRuta;
    private String rutaGeometry;
    private Integer duracionRutaSegundos;

    public UpdateRepartidorRequest() {
    }

    public UpdateRepartidorRequest(Double latitud, Double longitud, Double progresoRuta, String rutaGeometry, Integer duracionRutaSegundos) {
        this.latitud = latitud;
        this.longitud = longitud;
        this.progresoRuta = progresoRuta;
        this.rutaGeometry = rutaGeometry;
        this.duracionRutaSegundos = duracionRutaSegundos;
    }

    public Double getLatitud() {
        return latitud;
    }

    public void setLatitud(Double latitud) {
        this.latitud = latitud;
    }

    public Double getLongitud() {
        return longitud;
    }

    public void setLongitud(Double longitud) {
        this.longitud = longitud;
    }

    public Double getProgresoRuta() {
        return progresoRuta;
    }

    public void setProgresoRuta(Double progresoRuta) {
        this.progresoRuta = progresoRuta;
    }

    public String getRutaGeometry() {
        return rutaGeometry;
    }

    public void setRutaGeometry(String rutaGeometry) {
        this.rutaGeometry = rutaGeometry;
    }

    public Integer getDuracionRutaSegundos() {
        return duracionRutaSegundos;
    }

    public void setDuracionRutaSegundos(Integer duracionRutaSegundos) {
        this.duracionRutaSegundos = duracionRutaSegundos;
    }
}

