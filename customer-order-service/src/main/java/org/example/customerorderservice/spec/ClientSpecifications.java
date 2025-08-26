package org.example.customerorderservice.spec;

import org.example.customerorderservice.constant.Constant;
import org.example.customerorderservice.entity.Client;
import org.springframework.data.jpa.domain.Specification;

public final class ClientSpecifications {

    private ClientSpecifications() {}

    public static Specification<Client> keyword(String keyword) {
        return (root, cq, cb) -> {
            if (keyword == null || keyword.trim().length() < Constant.KEYWORD_MIN_SIZE) return cb.conjunction();
            String like = "%" + keyword.trim().toLowerCase() + "%";
            return cb.or(
                    cb.like(cb.lower(root.get("name")), like),
                    cb.like(cb.lower(root.get("email")), like),
                    cb.like(cb.lower(cb.coalesce(root.get("address"), "")), like)
            );
        };
    }

    public static Specification<Client> active(Boolean active) {
        if (active == null) return (root, cq, cb) -> cb.conjunction();
        return (root, cq, cb) -> cb.equal(root.get("active"), active);
    }
}
