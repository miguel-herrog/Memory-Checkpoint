package com.miguelherrog.memorycheckpoint.service;

import com.miguelherrog.memorycheckpoint.model.GameProfile;
import com.miguelherrog.memorycheckpoint.model.SaveSnapshot;
import com.miguelherrog.memorycheckpoint.util.HashUtil;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

public class RollbackService {

    public boolean restoreSnapshot(GameProfile profile, SaveSnapshot snapshot, String backupsDir) {
        Path backupPath = Path.of(snapshot.getBackupFilePath());
        Path targetSavePath = Path.of(profile.getLocalSavePath());

        try {
            // 1. Comprobar que el backup físico sigue existiendo
            if (!Files.exists(backupPath) || !Files.isRegularFile(backupPath)) {
                System.err.println("[ERROR] El archivo de backup no existe en disco: " + backupPath);
                return false;
            }

            // 2. Verificar integridad criptográfica del backup contra MariaDB
            String actualBackupHash = HashUtil.calculateSHA256(backupPath.toString());
            if (!actualBackupHash.equalsIgnoreCase(snapshot.getSha256Hash())) {
                System.err.println("[ERROR CRÍTICO] Integridad comprometida en el backup.");
                System.err.println("  Esperado (BD):    " + snapshot.getSha256Hash());
                System.err.println("  Calculado (Disco): " + actualBackupHash);
                System.err.println("[ABORTADO] No se ha modificado la partida actual.");
                return false;
            }
            System.out.println("[OK] Integridad SHA-256 del checkpoint verificada.");

            // 3. Crear copia preventiva si la partida actual existe y es diferente
            if (Files.exists(targetSavePath) && Files.isRegularFile(targetSavePath)) {
                String currentSaveHash = HashUtil.calculateSHA256(targetSavePath.toString());
                if (!currentSaveHash.equalsIgnoreCase(actualBackupHash)) {
                    Path safetyDir = Path.of(backupsDir, "profile_" + profile.getId(), "pre_rollback");
                    Files.createDirectories(safetyDir);

                    String originalName = targetSavePath.getFileName().toString();
                    int dotIndex = originalName.lastIndexOf('.');
                    String baseName = (dotIndex > 0) ? originalName.substring(0, dotIndex) : originalName;
                    String extension = (dotIndex > 0) ? originalName.substring(dotIndex) : "";

                    Path safetyCopy = safetyDir.resolve(baseName + "_pre_rollback_" + System.currentTimeMillis() + extension);
                    Files.copy(targetSavePath, safetyCopy, StandardCopyOption.REPLACE_EXISTING);
                    System.out.println("[INFO] Copia preventiva de la partida actual guardada en: " + safetyCopy);
                }
            } else if (targetSavePath.getParent() != null) {
                Files.createDirectories(targetSavePath.getParent());
            }

            // 4. Restaurar el archivo de partida
            Files.copy(backupPath, targetSavePath, StandardCopyOption.REPLACE_EXISTING);

            // 5. Verificación final tras la escritura
            String restoredHash = HashUtil.calculateSHA256(targetSavePath.toString());
            if (!restoredHash.equalsIgnoreCase(snapshot.getSha256Hash())) {
                System.err.println("[ERROR] El hash tras la copia no coincide. Revisa permisos o espacio en disco.");
                return false;
            }

            System.out.println("[ÉXITO] Checkpoint #" + snapshot.getId() + " restaurado correctamente en: " + targetSavePath);
            return true;

        } catch (IOException e) {
            System.err.println("[ERROR] Fallo de E/S durante la restauración: " + e.getMessage());
            return false;
        }
    }
}