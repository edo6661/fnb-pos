package com.kopinusa.pos.repository.adapter;

import com.kopinusa.pos.domain.repository.HealthCheckRepository;
import org.springframework.stereotype.Repository;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

@Repository
public class JdbcHealthCheckRepositoryAdapter implements HealthCheckRepository {

    private final DataSource dataSource;

    public JdbcHealthCheckRepositoryAdapter(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public boolean isDatabaseHealthy() {
        try (Connection conn = dataSource.getConnection();
             PreparedStatement stmt = conn.prepareStatement("SELECT 1");
             ResultSet rs = stmt.executeQuery()) {
            return rs.next();
        } catch (Exception ex) {
            return false;
        }
    }
}
