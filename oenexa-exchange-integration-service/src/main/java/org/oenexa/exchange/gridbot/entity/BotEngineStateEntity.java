package org.oenexa.exchange.gridbot.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "bot_engine_state")
public class BotEngineStateEntity {

    @Id
    @Column(name = "engine_key", length = 64, nullable = false)
    private String engineKey;

    @Column(name = "kill_switch_active", nullable = false)
    private boolean killSwitchActive;

    @Column(name = "kill_switch_actor", length = 128)
    private String killSwitchActor;

    @Column(name = "kill_switch_reason", length = 512)
    private String killSwitchReason;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public BotEngineStateEntity() {}

    public String getEngineKey() { return engineKey; }
    public void setEngineKey(String engineKey) { this.engineKey = engineKey; }

    public boolean isKillSwitchActive() { return killSwitchActive; }
    public void setKillSwitchActive(boolean killSwitchActive) { this.killSwitchActive = killSwitchActive; }

    public String getKillSwitchActor() { return killSwitchActor; }
    public void setKillSwitchActor(String killSwitchActor) { this.killSwitchActor = killSwitchActor; }

    public String getKillSwitchReason() { return killSwitchReason; }
    public void setKillSwitchReason(String killSwitchReason) { this.killSwitchReason = killSwitchReason; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
