# Informe — Fogón, app de recetas

**Parcial 2 · Aplicaciones Móviles · ACN4B**
Alumno: Mateo Teggi

## Objetivo de la aplicación

Fogón es una app de recetas caseras argentinas. Permite buscar recetas, adaptarlas a la cantidad de comensales, armar la lista de compras, cocinar paso a paso y cargar recetas propias.

## Cambios respecto del Parcial 1

- La app pasó de una pantalla a cinco, conectadas entre sí.
- Las recetas ya no están fijas en el código: se descargan de un archivo JSON.
- Las fotos se descargan desde su URL.
- El modo cocina pasó a ser una pantalla propia, con temporizador.
- La lista de compras ahora guarda los ingredientes y se comparte entre pantallas.

## Mockups

| 1. Inicio | 2. Detalle | 3. Modo cocina | 4. Nueva receta | 5. Lista de compras |
|---|---|---|---|---|
| ![Inicio](mockups/01-inicio.png) | ![Detalle](mockups/02-detalle-receta.png) | ![Modo cocina](mockups/03-modo-cocina.png) | ![Nueva receta](mockups/04-nueva-receta.png) | ![Lista de compras](mockups/05-lista-compras.png) |

## Pantallas desarrolladas

Capturas de la app en el emulador:

| 1. Inicio | 2. Detalle | 3. Modo cocina | 4. Nueva receta | 5. Lista de compras |
|---|---|---|---|---|
| ![Inicio](capturas/01-inicio.png) | ![Detalle](capturas/02-detalle-receta.png) | ![Modo cocina](capturas/03-modo-cocina.png) | ![Nueva receta](capturas/04-nueva-receta.png) | ![Lista de compras](capturas/05-lista-compras.png) |

## Mapa de navegación

```mermaid
flowchart LR
    Inicio -->|"tocar una receta: extra Recipe"| Detalle
    Detalle -->|"Empezar a cocinar: Bundle con nombre y pasos"| Cocina["Modo cocina"]
    Cocina -->|"Terminar: resultado"| Detalle
    Detalle -->|"Ver lista"| Compras["Lista de compras"]
    Inicio -->|"botón +"| Nueva["Nueva receta"]
    Nueva -->|"Guardar: resultado con Recipe"| Inicio
    Inicio <-->|"barra inferior"| Compras
    Compras -->|"botón +"| Nueva
```

## Funcionalidades y flujo por pantalla

### 1. Inicio (`MainActivity`)

- Descarga las recetas y muestra un indicador de carga. Si falla la conexión, avisa y ofrece reintentar.
- Muestra una receta destacada y la lista completa con foto, tiempo y dificultad.
- Filtra por categoría. Los botones se crean según las categorías recibidas.
- Busca por nombre o ingrediente, sin distinguir tildes ni mayúsculas.

**Flujo:** la persona busca o filtra, toca una receta y pasa al Detalle. Desde la barra inferior puede ir a Compras o crear una receta con el botón +.

### 2. Detalle de receta (`RecipeDetailActivity`)

- Recibe la receta elegida y descarga su foto.
- Los botones – / + recalculan las cantidades de los ingredientes.
- Cada ingrediente se puede tildar para indicar que ya se tiene.
- El corazón marca la receta como favorita.

**Flujo:** la persona ajusta las porciones, tilda lo que ya tiene y toca *Agregar a compras* para guardar lo que falta. Con *Empezar a cocinar* pasa al Modo cocina.

### 3. Modo cocina (`CookingActivity`)

- Muestra un paso por pantalla, con letra grande y barra de progreso.
- Los pasos con tiempo tienen un temporizador que se puede pausar.

**Flujo:** la persona recorre los pasos con *Anterior* y *Siguiente*. Al tocar *Terminar* vuelve al Detalle, que muestra un mensaje y cambia el botón a *Volver a cocinar*.

### 4. Nueva receta (`NewRecipeActivity`)

- Formulario con foto por URL, nombre, descripción, categoría, minutos y porciones.
- Los ingredientes y los pasos se agregan y se quitan de a uno.
- Valida los datos obligatorios antes de guardar.

**Flujo:** la persona completa el formulario y toca *Guardar receta*. La receta queda primera en la lista de Inicio.

### 5. Lista de compras (`ShoppingListActivity`)

- Agrupa los ingredientes por receta y muestra cuántos se compraron.
- Permite agregar ítems propios y borrar los comprados.

**Flujo:** la persona tilda lo que va comprando, suma lo que le falte y toca *Borrar comprados*.

## Cumplimiento de la consigna

| Requisito | Dónde se cumple |
|---|---|
| Varias pantallas con navegación | Cinco activities, conectadas con `Intent` y barra inferior |
| ConstraintLayout | Raíz de todas las pantallas |
| LinearLayout vertical y horizontal | Formularios, tarjetas, listas y barras |
| Button y TextView | Todas las pantallas |
| Contenido real con imágenes | Ocho recetas argentinas con foto |
| Eventos | Clicks, casillas, búsqueda en vivo y temporizador |
| Comportamiento dinámico | Recetas, ingredientes, pasos y compras se crean desde Java dentro de un `ScrollView` |
| Strings, dimensiones y colores | Carpeta `res/values`, con los strings separados por pantalla |
| Pasaje de datos entre activities | `Recipe` de Inicio a Detalle; resultados de Modo cocina y Nueva receta |
| Extras para el envío de paquetes | `Bundle` de Detalle a Modo cocina |
| Descarga de imágenes desde URL | `ImageDownloader` |
| Contenido desde URL con biblioteca | `ApiRequest`, con OkHttp y Gson |
| Convención de commits | [Conventional Commits](https://www.conventionalcommits.org/en/v1.0.0/) |

## Alcance

Las recetas creadas, los favoritos y la lista de compras no se guardan al cerrar la app. Esta versión no usa Firebase.

## Paleta y diseño

| Color | Uso |
|---|---|
| `#2F5D3A` verde hierba | Botones principales, porciones y casillas |
| `#C4491F` tomate | Llamados importantes y favorito |
| `#FAFAF7` fondo | Fondo general |
| `#E6EEE6` verde suave | Tarjetas de información |
| `#1D1F1C` tinta | Texto y fondo del modo cocina |

## Créditos de las fotos

Todas provienen de Wikimedia Commons. El crédito también aparece al final del Detalle de cada receta.

| Receta | Foto | Autor y licencia |
|---|---|---|
| Empanadas salteñas | [Ver original](https://commons.wikimedia.org/wiki/File:Empanadas_salte%C3%B1as_1.jpg) | Gonzalo Rivero · CC BY-SA 4.0 |
| Milanesa napolitana | [Ver original](https://commons.wikimedia.org/wiki/File:Milanesa_napolitana_argentina.jpg) | Horacio Cambeiro · CC BY 3.0 |
| Locro criollo | [Ver original](https://commons.wikimedia.org/wiki/File:Locro_argentino_(porci%C3%B3n).jpg) | Horacio Cambeiro · CC BY-SA 4.0 |
| Humita en chala | [Ver original](https://commons.wikimedia.org/wiki/File:Humitas_en_chala_tipicas_de_Argentina8.JPG) | Marcos Katz · CC BY 3.0 |
| Chipá | [Ver original](https://commons.wikimedia.org/wiki/File:Chipa_Paraguay.jpg) | Ekem at English Wikipedia · CC BY-SA 3.0 |
| Flan con dulce de leche | [Ver original](https://commons.wikimedia.org/wiki/File:Flan_con_dulce_de_leche_2.jpg) | Beatrice Murch · CC BY 2.0 |
| Alfajores de maicena | [Ver original](https://commons.wikimedia.org/wiki/File:Alfajores_de_maicena.jpg) | Aylin Oporto · CC BY-SA 4.0 |
| Pastelitos criollos | [Ver original](https://commons.wikimedia.org/wiki/File:Pastelitos_criollos_argentinos.jpg) | El rrienseolava · CC BY-SA 4.0 |
