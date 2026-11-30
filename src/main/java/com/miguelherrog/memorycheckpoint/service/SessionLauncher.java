package com.miguelherrog.memorycheckpoint.service;

import com.miguelherrog.memorycheckpoint.dao.PlaySessionDAO;
import com.miguelherrog.memorycheckpoint.dao.SaveSnapshotDAO;
import com.miguelherrog.memorycheckpoint.model.GameProfile;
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

    public void launchGameSession(GameProfile profile, String backupsDir) {
        launchGameSession(
                profile.getId(),
                profile.getEmulatorExecutable(),
                profile.getLocalSavePath(),
                backupsDir
        );
    }

    public void launchGameSession(int profileId, String emulatorCmd, String saveFilePath, String backupsDir) {
        try {
            File saveFile = new File(saveFilePath);
            if (!saveFile.exists() || !saveFile.isFile()) {
                System.err.println("[ERROR] No se encuentra el archivo de guardado: " + saveFilePath);
                return;
            }

            Path gameBackupDir = Path.of(backupsDir, "profile_" + profileId);
            Files.createDirectories(gameBackupDir);

            String initialHash = HashUtil.calculateSHA256(saveFilePath);
            System.out.println("[INFO] Hash inicial: " + initialHash);

            System.out.println("[INFO] Lanzando emulador: " + emulatorCmd);
            LocalDateTime startedAt = LocalDateTime.now();

            long duration = ProcessManager.launchAndMonitor(emulatorCmd);
            LocalDateTime endedAt = LocalDateTime.now();

            PlaySession session = new PlaySession(profileId, startedAt, endedAt, duration);
            if (new PlaySessionDAO().insertSession(session)) {
                System.out.println("[ÉXITO] Sesión registrada: " + duration + " segundos.");
            } else {
                System.err.println("[ERROR] No se pudo registrar la sesión en BD.");
            }

            String finalHash = HashUtil.calculateSHA256(saveFilePath);
            System.out.println("[INFO] Hash final: " + finalHash);

            if (!initialHash.equals(finalHash)) {
                SaveSnapshotDAO snapshotDAO = new SaveSnapshotDAO();

                if (snapshotDAO.existsByGameAndHash(profileId, finalHash)) {
                    System.out.println("[INFO] Esta versión exacta de la partida (SHA-256) ya existe en el historial. No se duplica el backup.");
                } else {
                    System.out.println("[DETECTADO] El archivo de guardado ha cambiado. Creando backup...");

                    String originalName = saveFile.getName();
                    int dotIndex = originalName.lastIndexOf('.');
                    String baseName = (dotIndex > 0) ? originalName.substring(0, dotIndex) : originalName;
                    String extension = (dotIndex > 0) ? originalName.substring(dotIndex) : "";

                    String backupFileName = baseName + "_" + System.currentTimeMillis() + extension;
                    Path backupPath = gameBackupDir.resolve(backupFileName);

                    Files.copy(saveFile.toPath(), backupPath, StandardCopyOption.REPLACE_EXISTING);

                    long fileSizeBytes = Files.size(backupPath);
                    SaveSnapshot snapshot = new SaveSnapshot(profileId, finalHash, fileSizeBytes, backupPath.toString());

                    if (snapshotDAO.insertSnapshot(snapshot)) {
                        System.out.println("[ÉXITO] Backup guardado en: " + backupPath);
                    } else {
                        System.err.println("[ERROR] Fallo al registrar el snapshot en BD.");
                    }
                }
            } else {
                System.out.println("[INFO] No se detectaron cambios en la partida.");
            }
        } catch (IOException e) {
            System.err.println("[ERROR] Problema con los archivos: " + e.getMessage());
        }
    }
}