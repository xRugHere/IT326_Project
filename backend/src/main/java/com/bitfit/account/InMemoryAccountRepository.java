package com.bitfit.account;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

import com.bitfit.model.Account;

/** Keeps accounts in memory for local runs and tests (when the "firebase" profile is off). */
@Repository
@Profile("!firebase")
public class InMemoryAccountRepository implements AccountRepository {

    private final Map<String, Account> accounts = new ConcurrentHashMap<>();

    @Override
    public Account save(Account account) {
        accounts.put(account.getAccountId(), account);
        return account;
    }

    @Override
    public Optional<Account> findById(String accountId) {
        return accountId == null ? Optional.empty() : Optional.ofNullable(accounts.get(accountId));
    }

    @Override
    public List<Account> findAllByUsername(String username) {
        if (username == null) {
            return List.of();
        }
        String lower = username.toLowerCase();
        return accounts.values().stream().filter(a -> lower.equals(a.getUsernameLower())).toList();
    }

    @Override
    public Optional<Account> findByTag(String username, String friendCode) {
        if (friendCode == null) {
            return Optional.empty();
        }
        return findAllByUsername(username).stream().filter(a -> friendCode.equals(a.getFriendCode())).findFirst();
    }

    @Override
    public Optional<Account> findByFirebaseUid(String firebaseUid) {
        if (firebaseUid == null) {
            return Optional.empty();
        }
        return accounts.values().stream().filter(a -> firebaseUid.equals(a.getFirebaseUid())).findFirst();
    }

    @Override
    public List<Account> findByPendingRequestFrom(String accountId) {
        return accounts.values().stream()
                .filter(a -> a.getProfile().getPendingRequestIds().contains(accountId))
                .toList();
    }

    @Override
    public void deleteById(String accountId) {
        accounts.remove(accountId);
    }
}
