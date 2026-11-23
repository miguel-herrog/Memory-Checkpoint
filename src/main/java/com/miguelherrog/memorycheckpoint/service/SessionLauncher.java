package com.miguelherrog.memorycheckpoint.service;

import com.miguelherrog.memorycheckpoint.dao.PlaySessionDAO;
import com.miguelherrog.memorycheckpoint.dao.SaveSnapshotDAO;
import com.miguelherrog.memorycheckpoint.model.PlaySession;
import com.miguelherrog.memorycheckpoint.model.SaveSnapshot;
import com.miguelherrog.memorycheckpoint.util.HashUtil;
import com.miguelherrog.memorycheckpoint.util.ProcessManager;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;

public class SessionLauncher {
    public void launchGameSession(int profileId, String emulatorCmd, String saveFilePath, String backupsDir) {
        try {
            File saveFile = new File(saveFilePath);
            if (!saveFile.exists()) {
                System.err.println("[ERROR] No se encuentra el archivo de guardado original: " + saveFilePath);
                return;
            }
            new File(backupsDir).mkdirs();

            String initialHash = HashUtil.calculateSHA256(saveFilePath);
            System.out.println("[INFO] Hash inicial: " + initialHash);

            System.out.println("[INFO] Lanzando emulador: " + emulatorCmd);
            LocalDateTime startedAt = LocalDateTime.now();

            long duration = ProcessManager.launchAndMonitor(emulatorCmd);
            LocalDateTime endedAt = LocalDateTime.now();

            PlaySession session = new PlaySession(profileId, startedAt, endedAt, duration);
            new PlaySessionDAO().insertSession(session);
            System.out.println("[ÉXITO] Sesión registrada: " + duration + " segundos.");

            String finalHash = HashUtil.calculateSHA256(saveFilePath);

            if (!initialHash.equals(finalHash)) {
                System.out.println("[DETECTADO] El archivo de guardado ha cambiado. Creando backup...");
                String backupFileName = "save_" + System.currentTimeMillis() + ".srm";
                Path backupPath = Path.of(backupsDir, backupFileName);

                Files.copy(Path.of(saveFilePath), backupPath, StandardCopyOption.REPLACE_EXISTING);

                long fileSizeBytes = Files.size(backupPath);
                SaveSnapshot snapshot = new SaveSnapshot(profileId, finalHash, fileSizeBytes, backupPath.toString());

                if (new SaveSnapshotDAO().insertSnapshot(snapshot)) {
                    System.out.println("[ÉXITO] Backup guardado en: " + backupPath);
                } else {
                    System.err.println("[ERROR] Fallo al registrar el snapshot en BD.");
                }
            } else {
                System.out.println("[INFO] No se detectaron cambios en la partida.");
            }

        } catch (IOException e) {
            System.err.println("[ERROR] Problema con los archivos: " + e.getMessage());
        }
    }
}