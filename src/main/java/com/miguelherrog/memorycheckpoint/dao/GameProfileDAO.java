package com.miguelherrog.memorycheckpoint.dao;

import com.miguelherrog.memorycheckpoint.model.GameProfile;
import com.miguelherrog.memorycheckpoint.util.DatabaseConnection;

import java.sql.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class GameProfileDAO {

    public List<GameProfile> getAllProfiles() {
        List<GameProfile> profiles = new ArrayList<>();
        String sql = "SELECT id, game_name, emulator_executable, local_save_path, created_at FROM game_profiles ORDER BY game_name ASC";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql);
             ResultSet rs = pstmt.executeQuery()) {

            while (rs.next()) {
                Timestamp ts = rs.getTimestamp("created_at");
                LocalDateTime createdAt = (ts != null) ? ts.toLocalDateTime() : null;

                profiles.add(new GameProfile(
                        rs.getInt("id"),
                        rs.getString("game_name"),
                        rs.getString("emulator_executable"),
                        rs.getString("local_save_path"),
                        createdAt
                ));
            }
        } catch (SQLException e) {
            System.err.println("[ERROR] No se pudieron cargar los perfiles: " + e.getMessage());
        }
        return profiles;
    }

    public boolean insertProfile(GameProfile profile) {
        String sql = "INSERT INTO game_profiles (game_name, emulator_executable, local_save_path) VALUES (?, ?, ?)";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

            pstmt.setString(1, profile.getGameName());
            pstmt.setString(2, profile.getEmulatorExecutable());
            pstmt.setString(3, profile.getLocalSavePath());

            int rows = pstmt.executeUpdate();
            if (rows > 0) {
                try (ResultSet keys = pstmt.getGeneratedKeys()) {
                    if (keys.next()) {
                        profile.setId(keys.getInt(1));
                    }
                }
                return true;
            }
        } catch (SQLException e) {
            System.err.println("[ERROR] No se pudo guardar el perfil: " + e.getMessage());
        }
        return false;
    }

    public boolean updateProfile(GameProfile profile) {
        String sql = "UPDATE game_profiles SET game_name = ?, emulator_executable = ?, local_save_path = ? WHERE id = ?";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setString(1, profile.getGameName());
            pstmt.setString(2, profile.getEmulatorExecutable());
            pstmt.setString(3, profile.getLocalSavePath());
            pstmt.setInt(4, profile.getId());

            return pstmt.executeUpdate() > 0;

        } catch (SQLException e) {
            System.err.println("[ERROR] No se pudo actualizar el perfil: " + e.getMessage());
            return false;
        }
    }

    public boolean deleteProfile(int profileId) {
        String sql = "DELETE FROM game_profiles WHERE id = ?";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setInt(1, profileId);
            return pstmt.executeUpdate() > 0;

        } catch (SQLException e) {
            System.err.println("[ERROR] No se pudo eliminar el perfil: " + e.getMessage());
            return false;
        }
    }
}