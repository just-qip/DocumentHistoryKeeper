package org.acme.security;

import jakarta.enterprise.context.RequestScoped;
import jakarta.ws.rs.NotAuthorizedException;
import org.acme.entity.Account;

import java.util.UUID;

/**
 * Аккаунт, аутентифицированный в текущем HTTP-запросе.
 */
@RequestScoped
public class CurrentAccount {

    private UUID id;

    /**
     * @param account аккаунт из фильтра (используется только для id)
     */
    public void set(Account account) {
        this.id = account == null ? null : account.id;
    }

    /**
     * @return managed-сущность из текущей сессии Hibernate или {@code null}
     */
    public Account get() {
        if (id == null) return null;
        return Account.findById(id);
    }

    /**
     * @return id аккаунта или {@code null}
     */
    public UUID id() {
        return id;
    }

    /**
     * Возвращает managed-сущность текущего аккаунта или бросает 401.
     * Защита в глубину: фильтр уже отклонил бы запрос без сессии,
     * но проверка защищает от вызова ресурса в обход фильтра (тесты, баги в @Priority).
     *
     * @return текущий аккаунт
     * @throws NotAuthorizedException если сессия отсутствует или аккаунт удалён
     */
    public Account require() {
        Account actor = get();
        if (actor == null || !actor.isActive()) {
            throw new NotAuthorizedException("missing or inactive session");
        }
        return actor;
    }
}