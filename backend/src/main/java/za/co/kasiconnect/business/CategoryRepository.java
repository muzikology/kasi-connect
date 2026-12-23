package za.co.kasiconnect.business;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class CategoryRepository {

    public record Category(UUID id, UUID parentId, String name, String slug) {
    }

    private final JdbcClient jdbc;

    public CategoryRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public List<Category> all() {
        return jdbc.sql("SELECT id, parent_id, name, slug FROM categories ORDER BY sort_order, name")
                .query((rs, row) -> new Category(rs.getObject("id", UUID.class),
                        rs.getObject("parent_id", UUID.class), rs.getString("name"), rs.getString("slug")))
                .list();
    }

    public boolean allExist(Set<UUID> ids) {
        return ids.isEmpty() || jdbc.sql("SELECT count(*) FROM categories WHERE id IN (:ids)")
                .param("ids", ids)
                .query(Long.class)
                .single() == ids.size();
    }
}
