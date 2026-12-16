# Reglas de R8 para el APK de lanzamiento de Amaranto.
# Las bibliotecas (Room, Hilt, Compose, AndroidX) traen sus propias reglas; aquí solo va lo nuestro.

# Los errores del APK de lanzamiento se leen con el archivo mapping.txt que guarda el CI:
# con esto conservan el nombre del archivo y el número de línea.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Los tipos con nombre se guardan en archivos y se leen por nombre: no deben cambiar de nombre.
-keepclassmembers enum com.amaranto.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
