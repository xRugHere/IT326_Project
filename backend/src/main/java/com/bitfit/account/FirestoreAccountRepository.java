package com.bitfit.account;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.ExecutionException;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

import com.bitfit.model.Account;
import com.google.api.core.ApiFuture;
import com.google.cloud.firestore.DocumentSnapshot;
import com.google.cloud.firestore.Firestore;
import com.google.cloud.firestore.Query;

/**
 * Stores accounts in the Firestore collection "accounts", one document per account, with the
 * account ID as the document ID. Active with the "firebase" profile.
 */
@Repository
@Profile("firebase")
public class FirestoreAccountRepository implements AccountRepository {

    private static final String COLLECTION = "accounts";

    private final Firestore firestore;

    public FirestoreAccountRepository(Firestore firestore) {
        this.firestore = firestore;
    }

    @Override
    public Account save(Account account) {
        await(firestore.collection(COLLECTION).document(account.getAccountId()).set(account));
        return account;
    }

    @Override
    public Optional<Account> findById(String accountId) {
        if (accountId == null || accountId.isBlank()) {
            return Optional.empty();
        }
        DocumentSnapshot snapshot = await(firestore.collection(COLLECTION).document(accountId).get());
        return Optional.ofNullable(snapshot.exists() ? snapshot.toObject(Account.class) : null);
    }

    @Override
    public List<Account> findAllByUsername(String username) {
        if (username == null) {
            return List.of();
        }
        return await(firestore.collection(COLLECTION)
                .whereEqualTo("usernameLower", username.toLowerCase(Locale.ROOT)).get())
                .toObjects(Account.class);
    }

    @Override
    public Optional<Account> findByTag(String username, String friendCode) {
        if (username == null || friendCode == null) {
            return Optional.empty();
        }
        return findOne(firestore.collection(COLLECTION)
                .whereEqualTo("usernameLower", username.toLowerCase(Locale.ROOT))
                .whereEqualTo("friendCode", friendCode));
    }

    @Override
    public Optional<Account> findByFirebaseUid(String firebaseUid) {
        if (firebaseUid == null) {
            return Optional.empty();
        }
        return findOne(firestore.collection(COLLECTION).whereEqualTo("firebaseUid", firebaseUid));
    }

    @Override
    public List<Account> findByPendingRequestFrom(String accountId) {
        return await(firestore.collection(COLLECTION).whereArrayContains("profile.pendingRequestIds", accountId).get())
                .toObjects(Account.class);
    }

    @Override
    public void deleteById(String accountId) {
        await(firestore.collection(COLLECTION).document(accountId).delete());
    }

    private Optional<Account> findOne(Query query) {
        List<Account> matches = await(query.limit(1).get()).toObjects(Account.class);
        return matches.isEmpty() ? Optional.empty() : Optional.of(matches.get(0));
    }

    private static <T> T await(ApiFuture<T> future) {
        try {
            return future.get();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while talking to Firestore", e);
        } catch (ExecutionException e) {
            throw new IllegalStateException("Firestore request failed", e.getCause());
        }
    }
}
