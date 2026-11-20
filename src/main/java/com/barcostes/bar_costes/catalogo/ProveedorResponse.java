package com.barcostes.bar_costes.catalogo;

public record ProveedorResponse(Integer id, String nombre, TipoProveedor tipoProveedor) {
        public static ProveedorResponse  from (Proveedor proveedor){
            return new ProveedorResponse(
                    proveedor.getId(),
                    proveedor.getNombre(),
                    proveedor.getTipo()
            );
        }



}
