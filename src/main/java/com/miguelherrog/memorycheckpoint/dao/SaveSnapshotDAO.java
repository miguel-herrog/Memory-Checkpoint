package com.miguelherrog.memorycheckpoint.dao;

import com.miguelherrog.memorycheckpoint.model.SaveSnapshot;
import com.miguelherrog.memorycheckpoint.util.DatabaseConnection;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class SaveSnapshotDAO {

    public boolean insertSnapshot(SaveSnapshot snapshot) {
        String sql = "INSERT INTO save_snapshots (game_id, sha256_hash, file_size_bytes, backup_file_path) VALUES (?, ?, ?, ?)";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setInt(1, snapshot.getGameId());
            pstmt.setString(2, snapshot.getSha256Hash());
            pstmt.setLong(3, snapshot.getFileSizeBytes());
            pstmt.setString(4, snapshot.getBackupFilePath());

            return pstmt.executeUpdate() > 0;

        } catch (SQLException e) {
            System.err.println("[ERROR] Fallo al insertar el snapshot: " + e.getMessage());
            return false;
        }
    }

    public List<SaveSnapshot> getSnapshotsByGameId(int gameId) {
        List<SaveSnapshot> snapshots = new ArrayList<>();
        String sql = """
                SELECT id, game_id, sha256_hash, file_size_bytes, backup_file_path, created_at
                FROM save_snapshots
                WHERE game_id = ?
                ORDER BY created_at DESC, id DESC
                """;

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setInt(1, gameId);

            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    SaveSnapshot snapshot = new SaveSnapshot();
                    snapshot.setId(rs.getInt("id"));
                    snapshot.setGameId(rs.getInt("game_id"));
                    snapshot.setSha256Hash(rs.getString("sha256_hash"));
                    snapshot.setFileSizeBytes(rs.getLong("file_size_bytes"));
                    snapshot.setBackupFilePath(rs.getString("backup_file_path"));

                    Timestamp ts = rs.getTimestamp("created_at");
                    if (ts != null) {
                        snapshot.setCreatedAt(ts.toLocalDateTime());
                    }

                    snapshots.add(snapshot);
                }
            }
        } catch (SQLException e) {
            System.err.println("[ERROR] No se pudo cargar el historial de snapshots: " + e.getMessage());
        }
        return snapshots;
    }

    public boolean existsByGameAndHash(int gameId, String sha256Hash) {
        String sql = "SELECT 1 FROM save_snapshots WHERE game_id = ? AND sha256_hash = ? LIMIT 1";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setInt(1, gameId);
            pstmt.setString(2, sha256Hash);

            try (ResultSet rs = pstmt.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            System.err.println("[ERROR] No se pudo comprobar el hash en BD: " + e.getMessage());
            return false;
        }
    }
}