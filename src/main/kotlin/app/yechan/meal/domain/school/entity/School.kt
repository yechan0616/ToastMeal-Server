package app.yechan.meal.domain.school.entity

import app.yechan.meal.global.common.entity.BaseEntity
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Table
import java.time.Instant

@Entity
@Table(name = "school")
class School(
    neisCode: String,
    officeCode: String,
    name: String,
    kind: SchoolKind,
    region: String,
    address: String?,
    syncedAt: Instant,
) : BaseEntity() {
    @Column(nullable = false, length = 10, updatable = false)
    var neisCode: String = neisCode
        protected set

    @Column(nullable = false, length = 10)
    var officeCode: String = officeCode
        protected set

    @Column(nullable = false, length = 100)
    var name: String = name
        protected set

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    var kind: SchoolKind = kind
        protected set

    @Column(nullable = false, length = 30)
    var region: String = region
        protected set

    @Column(length = 300)
    var address: String? = address
        protected set

    @Column(nullable = false)
    var syncedAt: Instant = syncedAt
        protected set
}
