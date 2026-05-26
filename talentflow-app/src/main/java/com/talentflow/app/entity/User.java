package com.talentflow.app.entity;

import io.jmix.core.annotation.DeletedBy;
import io.jmix.core.annotation.DeletedDate;
import io.jmix.core.entity.annotation.JmixGeneratedValue;
import io.jmix.core.metamodel.annotation.JmixEntity;
import jakarta.persistence.*;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedBy;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.Collections;
import java.util.UUID;

/**
 * JMIX application user.
 * Implements Spring Security's {@link UserDetails} so JMIX's security auto-
 * configuration can wire it to the {@code SecurityConfiguration}.
 *
 * <p>The matching {@link io.jmix.core.security.UserRepository} bean is
 * provided by {@link com.talentflow.app.security.AppUserRepository}.
 */
@JmixEntity
@Table(name = "USER_", indexes = {
        @Index(name = "IDX_USER_USERNAME", columnList = "USERNAME", unique = true)
})
@Entity(name = "User_")
public class User implements UserDetails {

    @JmixGeneratedValue
    @Id
    @Column(name = "ID", nullable = false, updatable = false)
    private UUID id;

    @Version
    @Column(name = "VERSION", nullable = false)
    private Integer version;

    @Column(name = "USERNAME", nullable = false)
    private String username;

    @Column(name = "PASSWORD")
    private String password;

    @Column(name = "FIRST_NAME")
    private String firstName;

    @Column(name = "LAST_NAME")
    private String lastName;

    @Column(name = "EMAIL")
    private String email;

    @Column(name = "ACTIVE")
    private Boolean active = true;

    @Column(name = "TIME_ZONE_ID")
    private String timeZoneId;

    // ── Auditing columns ──────────────────────────────────────────────────────

    @CreatedDate
    @Column(name = "CREATE_TS")
    private OffsetDateTime createTs;

    @CreatedBy
    @Column(name = "CREATED_BY")
    private String createdBy;

    @LastModifiedDate
    @Column(name = "UPDATE_TS")
    private OffsetDateTime updateTs;

    @LastModifiedBy
    @Column(name = "UPDATED_BY")
    private String updatedBy;

    @DeletedDate
    @Column(name = "DELETE_TS")
    private OffsetDateTime deleteTs;

    @DeletedBy
    @Column(name = "DELETED_BY")
    private String deletedBy;

    // ── UserDetails ───────────────────────────────────────────────────────────

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return Collections.emptyList();
    }

    @Override
    public String getPassword() {
        return password;
    }

    @Override
    public String getUsername() {
        return username;
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return Boolean.TRUE.equals(active);
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return Boolean.TRUE.equals(active) && deleteTs == null;
    }

    // ── Getters / Setters ─────────────────────────────────────────────────────

    public UUID getId()                   { return id; }
    public void setId(UUID id)            { this.id = id; }
    public Integer getVersion()           { return version; }
    public void setVersion(Integer v)     { this.version = v; }
    public void setUsername(String u)     { this.username = u; }
    public void setPassword(String p)     { this.password = p; }
    public String getFirstName()          { return firstName; }
    public void setFirstName(String s)    { this.firstName = s; }
    public String getLastName()           { return lastName; }
    public void setLastName(String s)     { this.lastName = s; }
    public String getEmail()              { return email; }
    public void setEmail(String s)        { this.email = s; }
    public Boolean getActive()            { return active; }
    public void setActive(Boolean a)      { this.active = a; }
    public String getTimeZoneId()         { return timeZoneId; }
    public void setTimeZoneId(String s)   { this.timeZoneId = s; }
    public OffsetDateTime getCreateTs()   { return createTs; }
    public String getCreatedBy()          { return createdBy; }
    public OffsetDateTime getUpdateTs()   { return updateTs; }
    public String getUpdatedBy()          { return updatedBy; }
    public OffsetDateTime getDeleteTs()   { return deleteTs; }
    public String getDeletedBy()          { return deletedBy; }
}
