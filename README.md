# Fogón

App de recetas argentinas para Android (Java). Parcial 2 de Aplicaciones Móviles — ACN4B — Mateo Teggi.

<p>
  <img src="docs/capturas/01-inicio.png" width="160" alt="Inicio">
  <img src="docs/capturas/02-detalle-receta.png" width="160" alt="Detalle de receta">
  <img src="docs/capturas/03-modo-cocina.png" width="160" alt="Modo cocina">
  <img src="docs/capturas/04-nueva-receta.png" width="160" alt="Nueva receta">
  <img src="docs/capturas/05-lista-compras.png" width="160" alt="Lista de compras">
</p>

## Pantallas

- **Ingreso:** inicio de sesión y creación de cuenta con correo y contraseña (Firebase Authentication).
- **Inicio:** recetas descargadas de internet y recetas propias, con búsqueda, filtro por categoría y botón para cerrar sesión.
- **Detalle:** porciones, ingredientes tildados y favorito, que se recuerdan al volver a abrir la receta.
- **Modo cocina:** un paso por pantalla, con temporizador.
- **Nueva receta:** formulario con ingredientes y pasos dinámicos.
- **Lista de compras:** ingredientes agrupados por receta, con progreso.

## Firebase

Cada persona ve solo sus datos, guardados en Cloud Firestore bajo `users/{uid}`:

- Favoritos, lista de compras y estado de cada receta (porciones, ingredientes tildados y si ya se cocinó).
- Recetas propias, en `users/{uid}/recipes/{id}`.

Las reglas de seguridad solo permiten leer y escribir `users/{uid}` y sus subcolecciones cuando `request.auth.uid == uid`. El archivo `app/google-services.json` está incluido en el repositorio.

Informe con funcionalidades, flujos y mockups: [docs/informe.md](docs/informe.md)

## Cómo correrla

1. Abrir la carpeta con Android Studio. Necesita el SDK de Android 37.
2. Esperar la sincronización de Gradle.
3. Ejecutar `app` en un emulador o dispositivo con Android 7.0 o superior y conexión a internet.
4. Crear una cuenta desde la pantalla de ingreso o iniciar sesión con una existente.
