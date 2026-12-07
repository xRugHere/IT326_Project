package com.bitfit.model;
import java.util.Objects;

/** A head-to-head challenge one friend sends another, based on a workout and a deadline. */
public class Challenge {

    private String challengeId;
    private String senderId;
    private String recipientId;
    private String workoutId;
    private String description;     // what they have to do, typed by the sender, e.g. "50 push-ups"
    private long deadline;          // milliseconds since 1970 (UTC)
    private ChallengeStatus status = ChallengeStatus.PENDING;
    private int pointValue;
    private String winnerId;

    public Challenge() {
    }

    /**Create Challenge (SRS 3.1.16). */
    public Challenge(String challengeId, String senderId, String recipientId,
                     String workoutId, long deadline, int pointValue) {
        // Check for null first to avoid a NullPointerException
        if (senderId == null || recipientId == null || challengeId == null) {
            throw new IllegalArgumentException("IDs cannot be null.");
        }
        // Check if the IDs match (a user should not be able to challenge themselves)
        if (senderId.equals(recipientId)) {
            throw new IllegalArgumentException("Challenger and recipient cannot have the same ID.");
        }

        this.challengeId = challengeId;
        this.senderId = senderId;
        this.recipientId = recipientId;
        this.workoutId = workoutId;
        this.deadline = deadline + java.time.Instant.now().toEpochMilli();
        this.pointValue = pointValue;
    }

    /** Recipient accepts (SRS 3.1.21). */
    public void accept(String userID) {
        // only a PENDING challenge can be accepted -> ACTIVE
        // only the recipient can accept
        if (this.status != ChallengeStatus.PENDING || !Objects.equals(userID, this.recipientId)) 
            return;
        
        this.status = ChallengeStatus.ACTIVE;
        System.out.println("Challenge activated");
    }

    /** Recipient declines (SRS 3.1.22). */
    public Challenge decline(String userId) {
        // only a PENDING challenge can be declined -> DECLINED
        // only the recipient can decline
        if (this.status != ChallengeStatus.PENDING || !Objects.equals(userId, this.recipientId))
            return this;
       
        this.status = ChallengeStatus.DECLINED;
        System.out.println("Challenge declined");
        return null;
        // return null to indicate that the challenge has been declined and should be removed from the system
    }

    /** Sender cancels before it is accepted (SRS 3.1.20). */
    public void cancel(String userId) {
        // only an PENDING challenge can be cancelled -> CANCELLED
        // only the sender can cancel
        if (this.status != ChallengeStatus.PENDING || !Objects.equals(userId, this.senderId))
            return;
        this.status = ChallengeStatus.CANCELLED;
        System.out.println("Challenge cancelled");
    }

    /** Ends an active challenge with a winner. */
    public void complete(String winnerId) {
        // only an ACTIVE challenge can be completed -> COMPLETED
        if (this.status != ChallengeStatus.ACTIVE)
            return;
        //null check and make sure the winnerId is either the recipient's or the sender's
        if (winnerId == null || !(Objects.equals(winnerId, this.recipientId)) && !(Objects.equals(winnerId, this.senderId)))
            return;
        this.status = ChallengeStatus.COMPLETED;
        this.winnerId = winnerId;
    }

    /** Marks the challenge expired if its deadline has passed. Returns true if it expired. */
    public boolean checkExpired() {
        // only an ACTIVE challenge can expire -> EXPIRED
        if (this.status != ChallengeStatus.ACTIVE)
            return false;
        if (java.time.Instant.now().toEpochMilli() > this.deadline) {
            this.status = ChallengeStatus.EXPIRED;
            return true;
        }
        return false;
    }

    public String getChallengeId() { return challengeId; }
    public void setChallengeId(String challengeId) { this.challengeId = challengeId; }

    public String getSenderId() { return senderId; }
    public void setSenderId(String senderId) { this.senderId = senderId; }

    public String getRecipientId() { return recipientId; }
    public void setRecipientId(String recipientId) { this.recipientId = recipientId; }

    public String getWorkoutId() { return workoutId; }
    public void setWorkoutId(String workoutId) { this.workoutId = workoutId; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public long getDeadline() { return deadline; }
    public void setDeadline(long deadline) { this.deadline = deadline; }

    public ChallengeStatus getStatus() { return status; }
    public void setStatus(ChallengeStatus status) { this.status = status; }

    public int getPointValue() { return pointValue; }
    public void setPointValue(int pointValue) { this.pointValue = pointValue; }

    public String getWinnerId() { return winnerId; }
    public void setWinnerId(String winnerId) { this.winnerId = winnerId; }
}
