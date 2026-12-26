package org.mizgir.telegram.auto.bot.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.util.List;
import lombok.Data;
import org.hibernate.annotations.JdbcType;
import org.hibernate.dialect.type.PostgreSQLEnumJdbcType;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

/**
 * Сущность уведомление СО.
 *
 * @author Ирина Мизгир
 * @date 10.12.2026 21:14
 */
@Data
@Entity
@Table(name = "MAINTENANCE_NOTIFICATIONS")
@EntityListeners(AuditingEntityListener.class)
public class MaintenanceNotificationEntity {

  /**
   * Идентификатор расходов.
   */
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Integer id;

  /**
   * Дата создания.
   */
  @CreatedDate
  @Column(name = "CREATION_DATE")
  private LocalDate creationDate;

  /**
   * Дата последнее изменения.
   */
  @LastModifiedDate
  @Column(name = "LAST_MODIFIED_DATE")
  private LocalDate lastModifiedDate;

  /**
   * Дистанция.
   */
  @Column(name = "DISTANCE")
  private Long distance;

  /**
   * Сообщение для уведомления.
   */
  @Column(name = "MESSAGE")
  private String message;

  /**
   * Сущность связанного СО.
   */
  @OneToOne(fetch = FetchType.EAGER)
  @JoinColumn(name = "MAINTENANCE_ID", referencedColumnName = "ID")
  private MaintenanceEntity maintenance;


  /**
   * Сущность связанного автомобиля.
   */
  @ManyToOne(fetch = FetchType.EAGER)
  @JoinColumn(name = "AUTO_ID", referencedColumnName = "ID")
  private AutoEntity auto;

  /**
   * Статус уведомления СО.
   */
  @JdbcType(PostgreSQLEnumJdbcType.class)
  @Enumerated(EnumType.STRING)
  @Column(name = "STATUS")
  private MaintenanceNotificationStatus status = MaintenanceNotificationStatus.ENTER_DISTANCE;

  /**
   * Статусы уведомления СО.
   */
  public enum MaintenanceNotificationStatus {

    /**
     * Ввод дистанции.
     */
    ENTER_DISTANCE,

    /**
     * Сообщение уведомления.
     */
    ENTER_MESSAGE,

    /**
     * Завершения ввода данных СО.
     */
    FINISHED,

    /**
     * Уведомление отправлено.
     */
    SENT;

    /**
     * Список статусов.
     */
    private static final List<MaintenanceNotificationStatus> VALUES = List.of(values());

    /**
     * Получение следующего статуса ввода уведомлений СО.
     *
     * @param status Статус уведомлений СО.
     * @return Следующий статус уведомлений СО.
     */
    public static MaintenanceNotificationStatus getNextStatus(MaintenanceNotificationStatus status) {
      return VALUES.get(VALUES.indexOf(status) + 1);

    }

  }
}
