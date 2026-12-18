package com.example.core.database

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

data class OrderWithDetails(
    @Embedded val order: OrderEntity,
    @Relation(parentColumn = "id", entityColumn = "order_id")
    val items: List<OrderItemEntity>,
    @Relation(parentColumn = "id", entityColumn = "order_id")
    val delivery: DeliveryDetailEntity?,
    @Relation(parentColumn = "id", entityColumn = "order_id")
    val pickup: PickupDetailEntity?,
    @Relation(parentColumn = "id", entityColumn = "order_id")
    val payments: List<PaymentEntity>,
    @Relation(parentColumn = "id", entityColumn = "order_id")
    val statusHistory: List<OrderStatusHistoryEntity>
)

@Dao
interface OrderAndPaymentDao {
    @Transaction
    @Query("SELECT * FROM orders ORDER BY scheduled_date DESC, scheduled_time ASC, created_at DESC")
    fun observeAllOrdersWithDetails(): Flow<List<OrderWithDetails>>

    @Transaction
    @Query("SELECT * FROM orders WHERE id = :orderId LIMIT 1")
    fun observeOrderWithDetails(orderId: String): Flow<OrderWithDetails?>

    @Transaction
    @Query("SELECT * FROM orders WHERE id = :orderId LIMIT 1")
    suspend fun getOrderWithDetailsOnce(orderId: String): OrderWithDetails?

    @Query("SELECT * FROM orders WHERE id = :orderId LIMIT 1")
    suspend fun getOrderById(orderId: String): OrderEntity?

    @Query("SELECT * FROM orders WHERE scheduled_date = :isoDate")
    suspend fun getOrdersByScheduledDate(isoDate: String): List<OrderEntity>

    @Query("SELECT COUNT(*) FROM orders WHERE order_number LIKE :prefixPattern")
    suspend fun countOrdersWithNumberPrefix(prefixPattern: String): Int

    @Query("SELECT * FROM orders")
    suspend fun getAllOrdersOnce(): List<OrderEntity>

    @Query("SELECT * FROM order_items")
    suspend fun getAllOrderItemsOnce(): List<OrderItemEntity>

    @Query("SELECT * FROM delivery_details")
    suspend fun getAllDeliveryDetailsOnce(): List<DeliveryDetailEntity>

    @Query("SELECT * FROM pickup_details")
    suspend fun getAllPickupDetailsOnce(): List<PickupDetailEntity>

    @Query("SELECT * FROM payments ORDER BY payment_date DESC")
    fun observeAllPayments(): Flow<List<PaymentEntity>>

    @Query("SELECT * FROM payments WHERE order_id = :orderId ORDER BY payment_date ASC")
    suspend fun getPaymentsForOrder(orderId: String): List<PaymentEntity>

    @Query("SELECT * FROM payments")
    suspend fun getAllPaymentsOnce(): List<PaymentEntity>

    @Query("SELECT * FROM order_status_history")
    suspend fun getAllStatusHistoryOnce(): List<OrderStatusHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertOrder(order: OrderEntity)

    @Update
    suspend fun updateOrder(order: OrderEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrderItems(items: List<OrderItemEntity>)

    @Query("DELETE FROM order_items WHERE order_id = :orderId")
    suspend fun deleteOrderItems(orderId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDeliveryDetail(detail: DeliveryDetailEntity)

    @Query("DELETE FROM delivery_details WHERE order_id = :orderId")
    suspend fun deleteDeliveryDetail(orderId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPickupDetail(detail: PickupDetailEntity)

    @Query("DELETE FROM pickup_details WHERE order_id = :orderId")
    suspend fun deletePickupDetail(orderId: String)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPayment(payment: PaymentEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertStatusHistory(history: OrderStatusHistoryEntity)

    @Transaction
    suspend fun saveFullOrderAtomic(
        order: OrderEntity,
        items: List<OrderItemEntity>,
        delivery: DeliveryDetailEntity?,
        pickup: PickupDetailEntity?,
        initialPayment: PaymentEntity?,
        initialHistory: OrderStatusHistoryEntity?
    ) {
        upsertOrder(order)
        deleteOrderItems(order.id)
        insertOrderItems(items)
        if (delivery != null) {
            deletePickupDetail(order.id)
            upsertDeliveryDetail(delivery)
        } else if (pickup != null) {
            deleteDeliveryDetail(order.id)
            upsertPickupDetail(pickup)
        }
        if (initialPayment != null) {
            insertPayment(initialPayment)
        }
        if (initialHistory != null) {
            insertStatusHistory(initialHistory)
        }
    }
}
