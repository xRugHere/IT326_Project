package com.bitfit.friend;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.bitfit.friend.FriendService.FriendRequest;
import com.bitfit.friend.FriendService.FriendsOverview;
import com.bitfit.friend.FriendService.SendResult;

/**
 * CONTROLLER layer: just maps the urls to the handler. every request needs
 * "Authorization: Bearer <firebase token>". each one sends back the whole friends page
 * (your tag, friends, incoming and sent requests) so the site can redraw it in one go
 *
 *   GET    /api/friends                          your friends page                     200
 *   POST   /api/friends/requests  {tag}          send a request to Marcos#0001         200 / 400 / 404 / 409
 *   POST   /api/friends/requests/{id}/accept     accept their request                  200 / 404
 *   POST   /api/friends/requests/{id}/deny       deny their request                    200 / 404
 *   DELETE /api/friends/{id}                     remove a friend (from both lists)     200 / 404
 */
@RestController
@RequestMapping("/api/friends")
public class FriendController {

    private static final String AUTH = "Authorization";

    private final FriendHandler handler;

    public FriendController(FriendHandler handler) {
        this.handler = handler;
    }

    @GetMapping
    public ResponseEntity<FriendsOverview> getFriends(@RequestHeader(name = AUTH, required = false) String auth) {
        return ResponseEntity.ok(handler.getFriends(auth));
    }

    @PostMapping("/requests")
    public ResponseEntity<SendResult> sendRequest(@RequestHeader(name = AUTH, required = false) String auth,
                                                  @RequestBody(required = false) FriendRequest request) {
        return ResponseEntity.ok(handler.sendRequest(auth, request));
    }

    @PostMapping("/requests/{accountId}/accept")
    public ResponseEntity<FriendsOverview> accept(@RequestHeader(name = AUTH, required = false) String auth,
                                                  @PathVariable String accountId) {
        return ResponseEntity.ok(handler.accept(auth, accountId));
    }

    @PostMapping("/requests/{accountId}/deny")
    public ResponseEntity<FriendsOverview> deny(@RequestHeader(name = AUTH, required = false) String auth,
                                                @PathVariable String accountId) {
        return ResponseEntity.ok(handler.deny(auth, accountId));
    }

    @DeleteMapping("/{accountId}")
    public ResponseEntity<FriendsOverview> remove(@RequestHeader(name = AUTH, required = false) String auth,
                                                  @PathVariable String accountId) {
        return ResponseEntity.ok(handler.remove(auth, accountId));
    }
}
