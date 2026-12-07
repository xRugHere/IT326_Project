package com.bitfit.account;

import java.security.SecureRandom;
import java.time.Clock;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.bitfit.model.Account;
import com.bitfit.model.AccountProfile;
import com.bitfit.model.Progress;

/**
 * SERVICE layer: the business rules for accounts (one BitFit account per login, every
 * username#friendCode tag is unique, users may only change their own account). Talks to the
 * database only through {@link AccountRepository}.
 */
@Service
public class AccountService {

    /** Friend codes are 0001-9999, so up to 9,999 people can share a username. */
    static final int MAX_FRIEND_CODE = 9999;

    private final AccountRepository repository;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();

    @Autowired
    public AccountService(AccountRepository repository) {
        this(repository, Clock.systemUTC());
    }

    AccountService(AccountRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    /** SRS 3.1.1 Create User Account. */
    public Account createAccount(Account newAccount) {
        if (repository.findByFirebaseUid(newAccount.getFirebaseUid()).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This login already has a BitFit account");
        }
        newAccount.setAccountId(UUID.randomUUID().toString());
        newAccount.setFriendCode(pickFreeFriendCode(newAccount.getUsername()));
        newAccount.setProfile(new AccountProfile());
        newAccount.setProgress(new Progress());            // 0 points, Bronze III
        newAccount.setCreatedAt(clock.millis());
        return repository.save(newAccount);
    }

    public Account getAccount(String accountId) {
        return repository.findById(accountId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No account with ID " + accountId));
    }

    /** The account linked to a login. 404 means the user signed in but hasn't created an account yet. */
    public Account getAccountByFirebaseUid(String firebaseUid) {
        return repository.findByFirebaseUid(firebaseUid)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No BitFit account for this login yet"));
    }

    /** Finds an account by its tag, e.g. ("Marcos", "0001"). Used by Send Friend Request (SRS 3.1.30). */
    public Account getAccountByTag(String username, String friendCode) {
        return repository.findByTag(username, friendCode)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No account " + username + "#" + friendCode));
    }

    /** SRS 3.1.2 Edit Account Preferences. Only the owner may edit; only non-null fields change. */
    public Account updateAccount(String requesterUid, String accountId, AccountUpdate update) {
        Account account = getAccount(accountId);
        requireOwner(account, requesterUid);

        if (update.username() != null) {
            // Moving to a different name: keep the same number unless someone with that name already has it.
            if (!sameUsername(update.username(), account.getUsername())
                    && repository.findByTag(update.username(), account.getFriendCode()).isPresent()) {
                account.setFriendCode(pickFreeFriendCode(update.username()));
            }
            account.setUsername(update.username());
        }
        if (update.profilePicture() != null) account.setProfilePicture(update.profilePicture());
        if (update.bio() != null) account.setBio(update.bio());
        if (update.age() != null) account.setAge(update.age());
        if (update.heightInches() != null) account.setHeightInches(update.heightInches());
        if (update.weightLbs() != null) account.setWeightLbs(update.weightLbs());
        if (update.allergies() != null) account.setAllergies(new ArrayList<>(update.allergies()));
        if (update.dislikedFoods() != null) account.setDislikedFoods(new ArrayList<>(update.dislikedFoods()));
        if (update.favoriteFoods() != null) account.setFavoriteFoods(new ArrayList<>(update.favoriteFoods()));
        if (update.dietaryRestrictions() != null) account.setDietaryRestrictions(new ArrayList<>(update.dietaryRestrictions()));
        return repository.save(account);
    }

    /** SRS 3.1.5 Delete User Account. Only the owner may delete. */
    public void deleteAccount(String requesterUid, String accountId) {
        Account account = getAccount(accountId);
        requireOwner(account, requesterUid);

        // Take this account off its friends' lists.
        for (String friendId : new ArrayList<>(account.getProfile().getFriendIds())) {
            repository.findById(friendId).ifPresent(friend -> {
                friend.getProfile().removeFriend(accountId);
                repository.save(friend);
            });
        }
        // Withdraw the friend requests this account sent that are still pending.
        for (Account other : repository.findByPendingRequestFrom(accountId)) {
            other.getProfile().denyFriendRequest(accountId);
            repository.save(other);
        }
        // Requests other users sent TO this account are stored on it, so they go with it.
        // TODO: once ChallengeService exists, cancel this account's challenges (profile.challengeIds).
        repository.deleteById(accountId);
    }

    private static void requireOwner(Account account, String requesterUid) {
        if (requesterUid == null || !requesterUid.equals(account.getFirebaseUid())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You can only change your own account");
        }
    }

    private static boolean sameUsername(String a, String b) {
        return b != null && a.toLowerCase(Locale.ROOT).equals(b.toLowerCase(Locale.ROOT));
    }

    /** A random number 0001-9999 that no one else with this username has. */
    private String pickFreeFriendCode(String username) {
        Set<String> taken = new HashSet<>();
        for (Account other : repository.findAllByUsername(username)) {
            taken.add(other.getFriendCode());
        }
        if (taken.size() >= MAX_FRIEND_CODE) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Too many accounts are named '" + username + "'. Please pick another username");
        }
        // Random guesses are quick while the name has few users; fall back to checking every number.
        for (int attempt = 0; attempt < 50; attempt++) {
            String code = formatFriendCode(1 + random.nextInt(MAX_FRIEND_CODE));
            if (!taken.contains(code)) {
                return code;
            }
        }
        for (int n = 1; n <= MAX_FRIEND_CODE; n++) {
            if (!taken.contains(formatFriendCode(n))) {
                return formatFriendCode(n);
            }
        }
        throw new IllegalStateException("No free friend code");   // unreachable: checked above
    }

    private static String formatFriendCode(int n) {
        return String.format("%04d", n);
    }
}
