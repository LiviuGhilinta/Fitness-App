package ro.aifitness.coach.entity;
import jakarta.persistence.*;import java.time.Instant;import java.util.UUID;
@Entity @Table(name="app_users",indexes=@Index(name="idx_user_email",columnList="email",unique=true))
public class UserEntity{
 @Id private String id=UUID.randomUUID().toString();@Column(nullable=false,unique=true) private String email;
 @Column(nullable=false) private String displayName;private String passwordHash;
 @Column(nullable=false) private String provider="LOCAL";@Column(nullable=false) private Instant createdAt=Instant.now();
 protected UserEntity(){} public UserEntity(String email,String displayName,String passwordHash,String provider){this.email=email;this.displayName=displayName;this.passwordHash=passwordHash;this.provider=provider;}
 public String getId(){return id;}public String getEmail(){return email;}public String getDisplayName(){return displayName;}public String getPasswordHash(){return passwordHash;}public String getProvider(){return provider;}
}