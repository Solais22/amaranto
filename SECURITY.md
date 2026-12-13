# Seguridad

## Versiones con soporte

Solo se corrige la [última versión publicada](../../releases/latest). Para actualizar, instala el
APK nuevo encima del anterior: tus documentos se conservan.

## Cómo avisar de una vulnerabilidad

No abras una incidencia pública. Usa los
[avisos privados de seguridad](../../security/advisories/new) del repositorio y cuenta:

- qué pasa y cómo repetirlo,
- la versión de Amaranto y la de Android,
- qué daño podría causar.

Intentamos responder en unos días y avisarte cuando haya una corrección.

## Verificar tu descarga

Cada versión se firma con la clave de Amaranto y trae en sus notas la huella **SHA-256** del APK.
Para comprobarla en una computadora:

```
sha256sum Amaranto-<versión>.apk
```

Debe coincidir con la de las notas. Para ver el certificado de firma:

```
apksigner verify --print-certs Amaranto-<versión>.apk
```

## Privacidad

Los documentos se quedan en tu teléfono. La app no tiene cuentas ni anuncios. Solo usa internet
para consultar si hay una versión nueva en GitHub.
