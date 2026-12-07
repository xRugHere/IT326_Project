package com.bitfit.account;

import java.util.List;
import java.util.Optional;

import com.bitfit.model.Account;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * for tests: the in-memory repository hands back the same objects it saved, so a service that
 * forgets to save would still pass. firestore hands back copies, so this copies too: a change
 * only sticks if it's saved
 */
public class CopyingAccountRepository implements AccountRepository {

    private final InMemoryAccountRepository stored = new InMemoryAccountRepository();
    private final ObjectMapper json = new ObjectMapper();

    private Account copy(Account account) {
        try {
            return json.readValue(json.writeValueAsString(account), Account.class);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private Optional<Account> copy(Optional<Account> account) { return account.map(this::copy); }
    private List<Account> copy(List<Account> list) { return list.stream().map(this::copy).toList(); }

    @Override public Account save(Account account) { stored.save(copy(account)); return account; }
    @Override public Optional<Account> findById(String id) { return copy(stored.findById(id)); }
    @Override public List<Account> findAllByUsername(String username) { return copy(stored.findAllByUsername(username)); }
    @Override public Optional<Account> findByTag(String username, String code) { return copy(stored.findByTag(username, code)); }
    @Override public Optional<Account> findByFirebaseUid(String uid) { return copy(stored.findByFirebaseUid(uid)); }
    @Override public List<Account> findByPendingRequestFrom(String id) { return copy(stored.findByPendingRequestFrom(id)); }
    @Override public void deleteById(String id) { stored.deleteById(id); }
}
