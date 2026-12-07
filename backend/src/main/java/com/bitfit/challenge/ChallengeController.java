package com.bitfit.challenge;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.bitfit.challenge.ChallengeService.ChallengeResult;
import com.bitfit.challenge.ChallengeService.ChallengesOverview;
import com.bitfit.challenge.ChallengeService.NewChallenge;

/**
 * CONTROLLER layer: just maps the urls to the handler. every request needs
 * "Authorization: Bearer <firebase token>". the actions send back a message plus the whole
 * challenges page so the site can redraw it in one go
 *
 *   GET  /api/challenges                    your challenges page                          200
 *   POST /api/challenges                    challenge a friend {friendAccountId,          201 / 400 / 403 / 404
 *                                           description, days, points}
 *   POST /api/challenges/{id}/accept        recipient accepts                             200 / 403 / 404 / 409
 *   POST /api/challenges/{id}/decline       recipient declines                            200 / 403 / 404 / 409
 *   POST /api/challenges/{id}/cancel        sender takes it back before it's accepted     200 / 403 / 404 / 409
 *   POST /api/challenges/{id}/complete      recipient finished it, gets the points        200 / 403 / 404 / 409
 */
@RestController
@RequestMapping("/api/challenges")
public class ChallengeController {

    private static final String AUTH = "Authorization";

    private final ChallengeHandler handler;

    public ChallengeController(ChallengeHandler handler) {
        this.handler = handler;
    }

    @GetMapping
    public ResponseEntity<ChallengesOverview> getChallenges(@RequestHeader(name = AUTH, required = false) String auth) {
        return ResponseEntity.ok(handler.getChallenges(auth));
    }

    @PostMapping
    public ResponseEntity<ChallengeResult> send(@RequestHeader(name = AUTH, required = false) String auth,
                                                @RequestBody(required = false) NewChallenge request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(handler.send(auth, request));
    }

    @PostMapping("/{challengeId}/accept")
    public ResponseEntity<ChallengeResult> accept(@RequestHeader(name = AUTH, required = false) String auth,
                                                  @PathVariable String challengeId) {
        return ResponseEntity.ok(handler.accept(auth, challengeId));
    }

    @PostMapping("/{challengeId}/decline")
    public ResponseEntity<ChallengeResult> decline(@RequestHeader(name = AUTH, required = false) String auth,
                                                   @PathVariable String challengeId) {
        return ResponseEntity.ok(handler.decline(auth, challengeId));
    }

    @PostMapping("/{challengeId}/cancel")
    public ResponseEntity<ChallengeResult> cancel(@RequestHeader(name = AUTH, required = false) String auth,
                                                  @PathVariable String challengeId) {
        return ResponseEntity.ok(handler.cancel(auth, challengeId));
    }

    @PostMapping("/{challengeId}/complete")
    public ResponseEntity<ChallengeResult> complete(@RequestHeader(name = AUTH, required = false) String auth,
                                                    @PathVariable String challengeId) {
        return ResponseEntity.ok(handler.complete(auth, challengeId));
    }
}
