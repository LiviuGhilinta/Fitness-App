package ro.aifitness.coach.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "workout_plans", indexes = @Index(name = "idx_workout_owner_date", columnList = "userEmail,createdAt"))
public class WorkoutPlanEntity {
    @Id private String id;
    @Column(nullable = false) private String userEmail;
    @Column(nullable = false) private String profileHash;
    @Column(nullable = false) private Instant createdAt;
    @Column(nullable = false, columnDefinition = "TEXT") private String snapshot;

    protected WorkoutPlanEntity() {}
    public WorkoutPlanEntity(String id, String userEmail, Instant createdAt, String profileHash, String snapshot) {
        this.id = id;
        this.userEmail = userEmail;
        this.createdAt = createdAt;
        this.profileHash = profileHash;
        this.snapshot = snapshot;
    }
    public String getSnapshot() { return snapshot; }
}
