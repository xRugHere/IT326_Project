package com.bitfit.account;

import java.util.List;
import java.util.Optional;

import com.bitfit.model.Account;

/**
 * REPOSITORY layer: the only place that reads or writes stored accounts.
 * The service depends on this interface, not on Firestore, so the storage can be swapped:
 * {@link FirestoreAccountRepository} in production, {@link InMemoryAccountRepository} for
 * local runs and tests.
 */
public interface AccountRepository {

    /** Inserts or replaces the account and returns it. */
    Account save(Account account);

    Optional<Account> findById(String accountId);

    /** Every account with this username, ignoring case (usernames can repeat). */
    List<Account> findAllByUsername(String username);

    /** The account with this tag, e.g. ("Marcos", "0001") for Marcos#0001. Username ignores case. */
    Optional<Account> findByTag(String username, String friendCode);

    Optional<Account> findByFirebaseUid(String firebaseUid);

    /** Accounts that have a pending friend request from the given account. */
    List<Account> findByPendingRequestFrom(String accountId);

    void deleteById(String accountId);
}
