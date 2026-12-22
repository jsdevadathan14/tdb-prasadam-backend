package com.tdb.prasadam.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.hibernate.annotations.BatchSize;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "prasadam_orders")
public class PrasadamOrder {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "temple_id")
    private Temple temple;

    private String devoteeName;

    /** Normalised: exactly 10 digits. */
    private String phone;

    private String collectionCounter;

    private LocalDate collectionDate;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private OrderStatus status = OrderStatus.PLACED;

    private BigDecimal totalAmount = BigDecimal.ZERO.setScale(2);

    private Instant placedAt;

    /** Null until the order is cancelled. */
    private Instant cancelledAt;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL)
    @OrderBy("id")
    @BatchSize(size = 100)
    private List<OrderLine> lines = new ArrayList<>();

    protected PrasadamOrder() {
    }

    public PrasadamOrder(Temple temple, String devoteeName, String phone, String collectionCounter,
                         LocalDate collectionDate, Instant placedAt) {
        this.temple = temple;
        this.devoteeName = devoteeName;
        this.phone = phone;
        this.collectionCounter = collectionCounter;
        this.collectionDate = collectionDate;
        this.placedAt = placedAt;
    }

    /** Adds a line and keeps the invariant: the total is always the sum of the line totals. */
    public void addLine(OrderLine line) {
        line.attachTo(this);
        lines.add(line);
        totalAmount = totalAmount.add(line.getLineTotal());
    }

    public void cancel(Instant cancelledAt) {
        this.status = OrderStatus.CANCELLED;
        this.cancelledAt = cancelledAt;
    }

    public Long getId() {
        return id;
    }

    public Temple getTemple() {
        return temple;
    }

    public String getDevoteeName() {
        return devoteeName;
    }

    public String getPhone() {
        return phone;
    }

    public String getCollectionCounter() {
        return collectionCounter;
    }

    public LocalDate getCollectionDate() {
        return collectionDate;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public Instant getPlacedAt() {
        return placedAt;
    }

    public Instant getCancelledAt() {
        return cancelledAt;
    }

    public List<OrderLine> getLines() {
        return Collections.unmodifiableList(lines);
    }
}
