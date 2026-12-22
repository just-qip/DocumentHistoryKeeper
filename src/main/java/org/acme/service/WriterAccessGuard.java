package org.acme.service;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.ForbiddenException;
import jakarta.ws.rs.NotAuthorizedException;
import jakarta.ws.rs.NotFoundException;
import org.acme.entity.Account;
import org.acme.entity.Document;
import org.acme.entity.ProjectAccess;
import org.acme.enums.ProjectRole;

import java.util.UUID;

/**
 * Проверка доступа к документу писателя на основе {@link ProjectAccess}.
 * Иерархия ролей: VIEWER < EDITOR < OWNER.
 */
@ApplicationScoped
public class WriterAccessGuard {

    /**
     * Проверяет, что аккаунт имеет доступ к документу не ниже указанной роли.
     *
     * @param actor      текущий пользователь (может быть {@code null} — тогда 401)
     * @param documentId идентификатор документа
     * @param minRole    минимально допустимая роль
     * @return документ, если доступ есть
     * @throws NotAuthorizedException если аккаунт не аутентифицирован
     * @throws NotFoundException      если документ не найден или удалён
     * @throws ForbiddenException     если доступа недостаточно
     */
    public Document require(Account actor, UUID documentId, ProjectRole minRole) {
        if (actor == null) {
            throw new NotAuthorizedException("missing session");
        }
        Document doc = Document.findById(documentId);
        if (doc == null || doc.deletedAt != null) {
            throw new NotFoundException("Document not found: " + documentId);
        }
        ProjectAccess pa = ProjectAccess
                .find("project.id = ?1 and account.id = ?2", doc.project.id, actor.id)
                .firstResult();
        if (pa == null || roleLevel(pa.role) < roleLevel(minRole)) {
            throw new ForbiddenException("insufficient access to document " + documentId);
        }
        return doc;
    }

    private int roleLevel(ProjectRole role) {
        return switch (role) {
            case VIEWER -> 1;
            case EDITOR -> 2;
            case OWNER -> 3;
        };
    }
}