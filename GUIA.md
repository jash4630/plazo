# JashFlow: guía de instalación por fases

JashFlow es un gestor de tareas con app nativa para Android y versión web, sincronizadas entre sí. Cada fase termina con una comprobación. No pases a la siguiente hasta que funcione.

No necesitas instalar herramientas de programación: GitHub compila el APK y publica la web.

| Fase | Resultado | Tiempo aproximado |
|---|---|---|
| 1. Base de datos | Servidor con usuarios, permisos y archivos | 15 min |
| 2. Web | Gestor completo en el ordenador | 20 min |
| 3. Android | APK firmado e instalado en el móvil | 25 min |
| 4. Equipo | Otras personas pueden asignarte tareas | 10 min |
| 5. Notificaciones inmediatas | Las solicitudes llegan casi al instante | 25 min |
| 6. Firebase Hosting (opcional) | Web en Firebase y código privado | 20 min |
| 7. Mantenimiento | Copias, cambios y ampliaciones | Cuando lo necesites |

## Cómo se consigue el coste de 0 €

| Pieza | Servicio | Límite gratuito que debes conocer |
|---|---|---|
| Datos, usuarios y archivos | Supabase, plan Free | 500 MB de datos y 1 GB de archivos |
| Compilar el APK y alojar la web | GitHub, plan Free | Gratis con repositorio público |
| Avisos de vencimiento | El propio móvil | Sin límite |
| Notificaciones inmediatas y web (fases 5 y 6) | Firebase, plan Spark | Mensajes sin coste; el alojamiento tiene cuota de espacio y tráfico |

Ninguno pide tarjeta para estos planes. Al no haber tarjeta, si superas un límite el servicio se restringe, pero no se te cobra. Estos límites pueden cambiar: confírmalos en supabase.com/pricing y github.com/pricing y firebase.google.com/pricing antes de empezar.

**En Firebase, quédate en el plan Spark.** El plan Blaze pide tarjeta y puede cobrar. Ningún paso de esta guía lo necesita.

**El repositorio será público** (la fase 6 permite hacerlo privado). Cualquiera podrá ver el código, pero no tus tareas. La clave que contiene (`publishable`) está pensada para ser pública: quien protege los datos es la base de datos.

**Supabase pausa los proyectos gratuitos tras unos 7 días sin actividad.** La app sincroniza a menudo y eso cuenta como uso. Si algún día se pausa, entra en supabase.com y pulsa **Restore project**.

---

## Fase 1. Base de datos

1. Entra en **supabase.com** y crea una cuenta.
2. Pulsa **New project**. Ponle el nombre `plazo`, genera una contraseña de base de datos, guárdala y elige una región europea.
3. Cuando termine de crearse, abre **SQL Editor** y pulsa **New query**.
4. Copia todo el contenido de `supabase/schema.sql`, pégalo y pulsa **Run**. Si Supabase advierte de una operación delicada, acéptala. Debe aparecer *Success*.
   Después, haz lo mismo con `supabase/003_idiomas.sql`.
5. Abre **Authentication > Sign In / Providers > Email**:
   - Desactiva **Confirm email**. El correo gratuito de Supabase no llega a personas ajenas a tu cuenta. En su lugar, un administrador aprueba a cada usuario.
   - Pon la longitud mínima de contraseña en **10**.
6. Abre **Project Settings** y copia dos datos:
   - La dirección del proyecto (**Project URL**), con forma `https://xxxx.supabase.co`.
   - La clave **publishable** (en **API Keys**), que empieza por `sb_publishable_`.
7. Pega esos datos en estos dos archivos, con cualquier editor de texto:
   - `web/src/config.ts`
   - `android/supabase.properties`

> Nunca uses la clave **secret** ni la **service_role**. Dan acceso total a los datos.

**Comprobación:** en **Table Editor** aparecen seis tablas: `profiles`, `assign_permissions`, `tasks`, `comments`, `attachments` y `notifications`.

---

## Fase 2. Web

1. Crea una cuenta en **github.com** e instala **GitHub Desktop** (desktop.github.com).
2. En GitHub Desktop, elige **File > Add local repository** y selecciona la carpeta `plazo`. Te dirá que aún no es un repositorio: pulsa **create a repository** y confirma.
3. Pulsa **Publish repository** y **desmarca** *Keep this code private*.
4. En la página del repositorio, abre **Settings > Pages** y en **Source** elige **GitHub Actions**.
5. Abre la pestaña **Actions**, elige **Web** y pulsa **Run workflow**. El primer intento automático puede haber fallado porque Pages aún no estaba activado.
6. Al terminar, la dirección de tu web aparece en **Settings > Pages**: `https://TU-USUARIO.github.io/plazo/`.
7. **Abre la web y crea tu cuenta enseguida.** La primera cuenta es la administradora.

**Comprobación:** crea una tarea con fecha límite, márcala como completada y búscala en **Historial**.

---

## Fase 3. Android

### 3.1 Crear la firma (una sola vez)

La firma permite instalar versiones nuevas encima de la anterior.

1. En tu repositorio de GitHub, pulsa **Code > Codespaces > Create codespace on main**. Se abre un terminal en el navegador.
2. Escribe `bash herramientas/crear-firma.sh` y pulsa Intro. Si dice que falta `keytool`, ejecuta antes `sudo apt-get update && sudo apt-get install -y default-jre-headless`.
3. Aparecen dos valores. Guárdalos en un gestor de contraseñas.
4. En el repositorio, abre **Settings > Secrets and variables > Actions** y crea dos secretos con **New repository secret**:
   - `KEYSTORE_PASSWORD`
   - `KEYSTORE_BASE64`
5. Borra el codespace en **github.com/codespaces** para que no consuma tu cuota.

### 3.2 Generar e instalar el APK

1. En **Actions**, elige **APK de Android** y pulsa **Run workflow**. Tarda unos minutos.
2. En el móvil, abre la página de tu repositorio, entra en **Releases** y descarga `jashflow.apk` de la versión **más reciente**. Las anteriores a crear la firma no se pueden actualizar.
3. Ábrelo. Android pedirá permiso para instalar aplicaciones desde el navegador: concédelo. Si Play Protect avisa de que no conoce la app, elige instalar de todos modos.
4. Entra con la misma cuenta que en la web y **permite las notificaciones**.
5. En **Configuración > Ajustes de batería**, busca JashFlow y elige *No optimizar* o *Sin restricciones*. En Xiaomi, Huawei, Oppo o Vivo, activa también el inicio automático.

**Comprobación:** crea en el ordenador una tarea que venza mañana. Aparece en el móvil en uno o dos segundos con la app abierta. Para probar el aviso, consulta la tabla siguiente.

### Cómo funcionan los avisos

| Aviso | Cuándo llega | Con la app cerrada | Sin internet |
|---|---|---|---|
| Faltan 7, 3 y 1 día | A las 9:00 de ese día | Sí | Sí, si la tarea ya se había sincronizado |
| Nueva solicitud, respuesta o comentario | Hasta la fase 4, unos 15 minutos después o más si el móvil está en reposo. Con la fase 5, casi al instante | Sí | No, llega al recuperar la conexión |

- Una tarea creada cuando ya ha pasado una de esas marcas no genera ese aviso. Por ejemplo, si a las 15:00 creas una que vence en 3 días, el siguiente aviso será el de 1 día.
- Si el móvil estaba apagado, el aviso llega al encenderlo.
- Si pulsas **Forzar detención** en los ajustes de Android, no habrá avisos hasta que vuelvas a abrir la app. Android lo impone a todas las apps.
- La web muestra los avisos en la campana, pero no los envía al escritorio.

**Prueba rápida del aviso:** en `android/app/src/main/java/app/plazo/reminders/Reminders.kt`, cambia `LocalTime.of(9, 0)` por una hora cercana, genera el APK e instálalo. Crea antes de esa hora una tarea que venza mañana, cierra la app y espera. Android puede retrasarlo unos minutos. Después restaura las 9:00.

---

## Fase 4. Equipo y permisos

1. Envía a la otra persona la dirección de la web o el APK para que cree su cuenta.
2. En **Configuración > Usuarios y roles**, pulsa **Dar acceso**. Hasta entonces no puede ver ni hacer nada.
3. En **Quién puede asignarme tareas**, activa a esa persona.
4. Ya puede crear una tarea y elegirte en el campo **Para**.
5. Tú la recibes en **Solicitudes** y puedes aceptarla, modificarla o rechazarla con un motivo. La otra persona recibe tu respuesta.

| Rol | Crear tareas propias | Asignar a quien lo autorice | Completar y comentar | Gestionar usuarios |
|---|---|---|---|---|
| Administrador | Sí | Sí | Sí | Sí |
| Miembro | Sí | Sí | Sí | No |
| Colaborador limitado | No | No | Sí | No |

Dentro de la app, el administrador no puede ver las tareas de los demás. Quien tenga acceso al panel de Supabase sí puede ver todos los datos.

**Comprobación:** pide a la otra persona que te asigne una tarea, modifica la fecha, acéptala y confirma que le llega el aviso.

---

## Fase 5. Notificaciones inmediatas

Haz esta fase cuando la 4 ya funcione. Los avisos de 7, 3 y 1 día no cambian: los sigue programando el móvil.

Cuando alguien te asigna una tarea, Supabase pide a Firebase que despierte tu móvil y la app descarga la novedad. Por Firebase no pasa el texto de tus tareas.

### 5.1 Crear el proyecto de Firebase

1. Entra en **console.firebase.google.com** y crea un proyecto llamado `plazo`. Puedes desactivar Google Analytics. Debe quedar en el plan **Spark**.
2. Añade una app de **Android** con el nombre de paquete exacto `com.jashflow.app`.
3. Descarga `google-services.json` y guárdalo en la carpeta `android/app/`. Ignora el resto de pasos que propone Firebase: ya están hechos.
4. Abre **Configuración del proyecto > Cuentas de servicio** y pulsa **Generar nueva clave privada**. Se descarga un archivo JSON.

> `google-services.json` puede subirse a GitHub, aunque GitHub quizá te avise de que contiene una clave de Google. El archivo de la **clave privada** no debe subirse ni compartirse nunca: guárdalo fuera de la carpeta `plazo`.

### 5.2 Preparar la base de datos

1. En Supabase, abre **SQL Editor > New query** y pega `supabase/002_notificaciones_push.sql`.
2. En la línea marcada con `<<<`, cambia `TU-PROYECTO` por el de tu dirección de Supabase.
3. Pulsa **Run**. El resultado muestra `PUSH_SECRET`: cópialo.

### 5.3 Crear la función

1. En Supabase, abre **Edge Functions** y crea una función nueva desde el editor del navegador.
2. Llámala exactamente `push`, sustituye el código de ejemplo por el de `supabase/functions/push/index.ts` y pulsa **Deploy**.
3. En los ajustes de la función, desactiva **Verify JWT**. La función se protege con `PUSH_SECRET`.
4. En **Edge Functions > Secrets**, crea dos secretos:
   - `PUSH_SECRET`: el valor que has copiado.
   - `FIREBASE_SERVICE_ACCOUNT`: el contenido completo del archivo JSON de la clave privada.

### 5.4 Actualizar la app

1. En GitHub Desktop, pulsa **Commit to main** y **Push origin**.
2. Cuando termine **Actions**, instala el APK nuevo encima del anterior y abre la app una vez.

**Comprobación:** en Supabase, la tabla `device_tokens` tiene una fila. Cierra la app y pide a otra persona que te asigne una tarea: la notificación debe llegar en segundos.

| Si no llega | Revisa |
|---|---|
| `device_tokens` está vacía | Que `google-services.json` esté en `android/app/` y que hayas abierto el APK nuevo |
| La función no tiene registros en **Logs** | Que se llame `push` y que la dirección de 5.2 sea correcta |
| Los registros o invocaciones muestran 401 | Que `PUSH_SECRET` coincida y que **Verify JWT** esté desactivado |
| Aparece *Google no acepta la cuenta de servicio* | Que hayas pegado el JSON completo, con las llaves |

Si algo falla en este recorrido, no pierdes el aviso: llega con la sincronización de cada 15 minutos.

---

## Fase 6. Firebase Hosting (opcional)

Merece la pena si quieres que el código sea privado o una dirección como `https://plazo-xxxx.web.app`.

1. En la consola de Firebase, abre **Hosting** y pulsa **Comenzar**. Avanza hasta el final sin ejecutar los comandos.
2. Abre **console.cloud.google.com**, elige el mismo proyecto y entra en **IAM y administración > Cuentas de servicio**. Si te ofrece una prueba gratuita con tarjeta, ignórala.
3. Crea una cuenta llamada `github-web` con estos tres roles: **Administrador de Firebase Hosting**, **Visualizador de Firebase** y **Visualizador de claves de API**.
4. Abre esa cuenta, entra en **Claves > Agregar clave > Crear clave nueva > JSON** y guarda el archivo fuera de la carpeta `plazo`.
5. En GitHub, abre **Settings > Secrets and variables > Actions**:
   - En **Secrets**, crea `FIREBASE_HOSTING_ACCOUNT` con el contenido completo de ese JSON.
   - En **Variables**, crea `FIREBASE_PROJECT_ID` con el ID del proyecto (aparece en la configuración de Firebase).
6. En **Actions**, ejecuta **Web**. La dirección final aparece en **Hosting**.
7. Si quieres, haz privado el repositorio en **Settings > General > Change visibility**. La dirección de GitHub Pages dejará de funcionar.

**Comprobación:** abre la dirección nueva, inicia sesión y comprueba que ves tus tareas.

Con el repositorio privado, solo tú podrás descargar el APK de **Releases**, con tu sesión de GitHub iniciada en el móvil. A las demás personas tendrás que enviárselo. GitHub limita además los minutos gratuitos de compilación al mes, aunque para este proyecto deberían sobrar.

Para volver a GitHub Pages, borra la variable `FIREBASE_PROJECT_ID` y ejecuta **Web** otra vez con el repositorio público.

---

## Fase 7. Mantenimiento

### Publicar un cambio

Edita los archivos, abre GitHub Desktop, pulsa **Commit to main** y después **Push origin**. La web se actualiza sola y, si cambió la carpeta `android`, aparece un APK nuevo en **Releases**. Instálalo encima del anterior.

### Dónde está cada cosa

| Quiero cambiar | Archivo |
|---|---|
| Días u hora de los avisos | `android/.../reminders/Reminders.kt` |
| Textos e idiomas (español, catalán e inglés) | `web/src/lib/texts.ts` y `android/.../i18n/Texts.kt` |
| Colores | `web/src/styles.css` y `android/.../ui/Theme.kt` |
| Reglas de permisos, repeticiones y avisos entre personas | `supabase/schema.sql` |
| Comunicación con el servidor | `web/src/lib/api.ts` y `android/.../data/Repository.kt` |
| Notificaciones inmediatas | `supabase/002_notificaciones_push.sql`, `supabase/functions/push/index.ts` y `android/.../reminders/Push.kt` |
| Pantallas | `web/src/components/` y `android/.../ui/` |

La base de datos aplica las reglas importantes una sola vez para web y móvil. Por eso una función nueva suele hacerse en este orden: base de datos, `api.ts` y `Repository.kt`, y por último las pantallas.

**No vuelvas a ejecutar `schema.sql` entero en un proyecto que ya tiene datos.** Para cada cambio, crea un archivo nuevo (por ejemplo, `supabase/004_etiquetas.sql`) con solo lo que añades y ejecútalo en SQL Editor.

### Copias de seguridad

El plan gratuito no incluye copias automáticas. Una vez al mes, abre cada tabla en **Table Editor** y expórtala como CSV. Los archivos adjuntos se descargan desde **Storage**.

### Problemas frecuentes

| Problema | Solución |
|---|---|
| Al crear una cuenta pide confirmar el correo | Repite el paso 5 de la fase 1, borra ese usuario en **Authentication > Users** y créalo de nuevo |
| No hay conexión, pero sí tengo internet | Comprueba en supabase.com si el proyecto está pausado y restáuralo |
| *Aplicación no instalada* al actualizar | El APK tiene otra firma. Desinstala la app y repite el apartado 3.1. Tus tareas siguen en el servidor |
| Un usuario olvidó su contraseña | Ejecuta en SQL Editor la consulta de abajo y pídele que la cambie en **Configuración** |
| Falla la compilación en Actions | Abre el paso en rojo y copia el mensaje de error |

```sql
update auth.users
set encrypted_password = extensions.crypt('contraseña-provisional', extensions.gen_salt('bf'))
where email = 'persona@ejemplo.com';
```

### Límites de esta versión

- Sin conexión puedes consultar las tareas, pero no crear ni modificar.
- Cada archivo adjunto puede ocupar hasta 10 MB.
- Se muestran hasta 1.000 tareas pendientes y las 1.000 completadas más recientes.
- La web y el móvil aplican los mismos permisos, pero los avisos automáticos de vencimiento solo existen en Android.

### Instalar APK fuera de Google Play

Google ha anunciado que irá exigiendo por países que los desarrolladores se identifiquen, también para apps instaladas fuera de Play. Ha anunciado además una modalidad gratuita para aficionados con pocos dispositivos. Consulta la situación en España en developer.android.com/developer-verification.

### Siguientes ampliaciones posibles

1. Crear y modificar tareas sin conexión.
2. Subtareas y etiquetas.
3. Widget para la pantalla de inicio de Android.
