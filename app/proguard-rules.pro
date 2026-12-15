# Reglas para la versión comprimida (release).
# Las librerías (Room, ML Kit, CameraX, Credential Manager) traen sus propias reglas.

# Credential Manager con Google: lo pide su documentación.
-if class androidx.credentials.CredentialManager
-keep class androidx.credentials.playservices.** { *; }
