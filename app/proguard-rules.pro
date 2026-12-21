# Reglas para la versión comprimida (release).
# Las librerías (Room, ML Kit, CameraX, Credential Manager) traen sus propias reglas.

# ML Kit crea sus registradores por su nombre y con su constructor vacío.
# Su regla solo guarda la clase, y en el modo completo de R8 el constructor se borra:
# el lector de códigos sale vacío y la app se cierra al abrir el escáner.
-keep class * implements com.google.firebase.components.ComponentRegistrar { <init>(); }

# Credential Manager con Google: lo pide su documentación.
-if class androidx.credentials.CredentialManager
-keep class androidx.credentials.playservices.** { *; }
