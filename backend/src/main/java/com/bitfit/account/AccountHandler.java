package com.bitfit.account;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import com.bitfit.auth.AuthenticatedUser;
import com.bitfit.auth.TokenVerifier;
import com.bitfit.model.Account;
import com.bitfit.model.Progress;
import com.bitfit.model.Rank;

/**
 * HANDLER layer: works out who is making the request (from their login token), checks that
 * request input is well-formed, converts request DTOs into model objects for the service, and
 * converts the results back into response DTOs.
 */
@Component
public class AccountHandler {

    static final Pattern USERNAME = Pattern.compile("[A-Za-z0-9_]{3,20}");
    /** A friend tag: a username, "#", and a 4-digit friend code, e.g. Marcos#0001. */
    static final Pattern TAG = Pattern.compile("([A-Za-z0-9_]{3,20})#(\\d{4})");
    static final int MIN_AGE = 13, MAX_AGE = 120;
    static final double MIN_HEIGHT_IN = 36, MAX_HEIGHT_IN = 108;      // 3 ft to 9 ft
    static final double MIN_WEIGHT_LBS = 50, MAX_WEIGHT_LBS = 1000;
    static final int MAX_BIO_LENGTH = 300;
    static final int MAX_PICTURE_URL_LENGTH = 500;
    static final int MAX_LIST_ITEMS = 30;
    static final int MAX_LIST_ITEM_LENGTH = 40;

    private final AccountService service;
    private final TokenVerifier tokenVerifier;

    public AccountHandler(AccountService service, TokenVerifier tokenVerifier) {
        this.service = service;
        this.tokenVerifier = tokenVerifier;
    }

    /** Creates the BitFit account for the signed-in user. */
    public AccountResponse createAccount(String authorizationHeader, CreateAccountRequest request) {
        AuthenticatedUser user = authenticate(authorizationHeader);
        if (request == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Request body is required");
        }
        List<String> problems = new ArrayList<>();
        String username = checkUsername(request.username(), true, problems);
        checkAge(request.age(), true, problems);
        checkHeight(request.heightInches(), true, problems);
        checkWeight(request.weightLbs(), true, problems);
        throwIfAny(problems);

        Account account = new Account();
        account.setFirebaseUid(user.uid());
        account.setEmail(user.email());
        account.setUsername(username);
        account.setAge(request.age());
        account.setHeightInches(request.heightInches());
        account.setWeightLbs(request.weightLbs());
        return toResponse(service.createAccount(account));
    }

    /** The signed-in user's own account. */
    public AccountResponse getMyAccount(String authorizationHeader) {
        AuthenticatedUser user = authenticate(authorizationHeader);
        return toResponse(service.getAccountByFirebaseUid(user.uid()));
    }

    public AccountResponse getAccount(String authorizationHeader, String accountId) {
        AuthenticatedUser user = authenticate(authorizationHeader);
        return toResponseFor(service.getAccount(accountId), user);
    }

    /** Finds an account by its tag, e.g. "Marcos#0001" (username ignores case). */
    public AccountResponse findAccount(String authorizationHeader, String tag) {
        AuthenticatedUser user = authenticate(authorizationHeader);
        Matcher match = tag == null ? null : TAG.matcher(tag.trim());
        if (match == null || !match.matches() || match.group(2).equals("0000")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Enter a friend tag like Marcos#0001");
        }
        return toResponseFor(service.getAccountByTag(match.group(1), match.group(2)), user);
    }

    public AccountResponse updateAccount(String authorizationHeader, String accountId, UpdateAccountRequest request) {
        AuthenticatedUser user = authenticate(authorizationHeader);
        if (request == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Request body is required");
        }
        List<String> problems = new ArrayList<>();
        String username = checkUsername(request.username(), false, problems);
        checkAge(request.age(), false, problems);
        checkHeight(request.heightInches(), false, problems);
        checkWeight(request.weightLbs(), false, problems);
        String bio = checkBio(request.bio(), problems);
        String picture = checkPicture(request.profilePicture(), problems);
        List<String> allergies = cleanList(request.allergies(), "Allergies", problems);
        List<String> disliked = cleanList(request.dislikedFoods(), "Disliked foods", problems);
        List<String> favorite = cleanList(request.favoriteFoods(), "Favorite foods", problems);
        List<String> restrictions = cleanList(request.dietaryRestrictions(), "Dietary restrictions", problems);
        throwIfAny(problems);

        AccountUpdate update = new AccountUpdate(username, picture, bio, request.age(), request.heightInches(),
                request.weightLbs(), allergies, disliked, favorite, restrictions);
        return toResponse(service.updateAccount(user.uid(), accountId, update));
    }

    public void deleteAccount(String authorizationHeader, String accountId) {
        AuthenticatedUser user = authenticate(authorizationHeader);
        service.deleteAccount(user.uid(), accountId);
    }

    /** Reads "Authorization: Bearer <Firebase ID token>" and returns the verified user. */
    AuthenticatedUser authenticate(String authorizationHeader) {
        if (authorizationHeader == null || !authorizationHeader.startsWith("Bearer ")) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sign in first");
        }
        String token = authorizationHeader.substring("Bearer ".length()).trim();
        if (token.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sign in first");
        }
        return tokenVerifier.verify(token);
    }

    AccountResponse toResponse(Account account) {
        Progress progress = account.getProgress() == null ? new Progress() : account.getProgress();
        Rank rank = progress.getRank() == null ? Rank.forPoints(progress.getTotalPoints()) : progress.getRank();
        return new AccountResponse(
                account.getAccountId(),
                account.getUsername(),
                account.getEmail(),
                account.getFriendCode(),
                account.getProfilePicture(),
                account.getBio(),
                account.getAge(),
                account.getHeightInches(),
                account.getWeightLbs(),
                List.copyOf(account.getAllergies()),
                List.copyOf(account.getDislikedFoods()),
                List.copyOf(account.getFavoriteFoods()),
                List.copyOf(account.getDietaryRestrictions()),
                progress.getTotalPoints(),
                rank.displayName(),
                rank.pointsToNextDivision(progress.getTotalPoints()),
                account.getProfile().getFriendIds().size(),
                account.getProfile().getPendingRequestIds().size(),
                account.getCreatedAt());
    }

    /** Someone else's account: everything except their email. */
    private AccountResponse toResponseFor(Account account, AuthenticatedUser viewer) {
        AccountResponse r = toResponse(account);
        if (viewer.uid().equals(account.getFirebaseUid())) {
            return r;
        }
        return new AccountResponse(r.accountId(), r.username(), null, r.friendCode(), r.profilePicture(), r.bio(),
                r.age(), r.heightInches(), r.weightLbs(), r.allergies(), r.dislikedFoods(), r.favoriteFoods(),
                r.dietaryRestrictions(), r.totalPoints(), r.rank(), r.pointsToNextRank(), r.friendCount(),
                r.pendingFriendRequests(), r.createdAt());
    }

    // ---------------------------------------------------------------- validation helpers

    private static String checkUsername(String username, boolean required, List<String> problems) {
        if (username == null) {
            if (required) problems.add("Username is required");
            return null;
        }
        String trimmed = username.trim();
        if (!USERNAME.matcher(trimmed).matches()) {
            problems.add("Username must be 3-20 letters, numbers or underscores");
        }
        return trimmed;
    }

    private static void checkAge(Integer age, boolean required, List<String> problems) {
        if (age == null) {
            if (required) problems.add("Age is required");
        } else if (age < MIN_AGE || age > MAX_AGE) {
            problems.add("Age must be " + MIN_AGE + "-" + MAX_AGE);
        }
    }

    private static void checkHeight(Double inches, boolean required, List<String> problems) {
        if (inches == null) {
            if (required) problems.add("Height is required");
        } else if (inches.isNaN() || inches < MIN_HEIGHT_IN || inches > MAX_HEIGHT_IN) {
            problems.add("Height must be " + (int) MIN_HEIGHT_IN + "-" + (int) MAX_HEIGHT_IN + " inches");
        }
    }

    private static void checkWeight(Double lbs, boolean required, List<String> problems) {
        if (lbs == null) {
            if (required) problems.add("Weight is required");
        } else if (lbs.isNaN() || lbs < MIN_WEIGHT_LBS || lbs > MAX_WEIGHT_LBS) {
            problems.add("Weight must be " + (int) MIN_WEIGHT_LBS + "-" + (int) MAX_WEIGHT_LBS + " lbs");
        }
    }

    private static String checkBio(String bio, List<String> problems) {
        if (bio == null) {
            return null;
        }
        String trimmed = bio.trim();
        if (trimmed.length() > MAX_BIO_LENGTH) {
            problems.add("Bio must be at most " + MAX_BIO_LENGTH + " characters");
        }
        return trimmed;
    }

    /** An http(s) image URL, or "" to remove the picture. */
    private static String checkPicture(String url, List<String> problems) {
        if (url == null) {
            return null;
        }
        String trimmed = url.trim();
        if (!trimmed.isEmpty() && !(trimmed.startsWith("https://") || trimmed.startsWith("http://"))) {
            problems.add("Profile picture must be an http(s) link");
        } else if (trimmed.length() > MAX_PICTURE_URL_LENGTH) {
            problems.add("Profile picture link is too long");
        }
        return trimmed;
    }

    /** Trims each item, drops blanks and repeats (ignoring case), and checks the sizes. */
    static List<String> cleanList(List<String> items, String label, List<String> problems) {
        if (items == null) {
            return null;
        }
        List<String> cleaned = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (String item : items) {
            String trimmed = item == null ? "" : item.trim();
            if (trimmed.isEmpty() || !seen.add(trimmed.toLowerCase(Locale.ROOT))) {
                continue;
            }
            if (trimmed.length() > MAX_LIST_ITEM_LENGTH) {
                problems.add(label + ": '" + trimmed.substring(0, 20) + "...' is longer than "
                        + MAX_LIST_ITEM_LENGTH + " characters");
            }
            cleaned.add(trimmed);
        }
        if (cleaned.size() > MAX_LIST_ITEMS) {
            problems.add(label + " can have at most " + MAX_LIST_ITEMS + " items");
        }
        return cleaned;
    }

    private static void throwIfAny(List<String> problems) {
        if (!problems.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, String.join("; ", problems));
        }
    }
}
