package com.carrental.booking.infrastructure.mapper;


import com.carrental.booking.domain.entity.Booking;
import com.carrental.booking.infrastructure.entity.BookingEntity;
import org.springframework.stereotype.Component;

@Component
public class BookingMapper {

    public BookingEntity toEntity(Booking booking) {
        if (booking == null) {
            return null;
        }
        BookingEntity entity = new BookingEntity();
        entity.setId(booking.getId());
        entity.setCreatedAt(booking.getCreatedAt());
        entity.setUpdatedAt(booking.getUpdatedAt());
        entity.setCreatedBy(booking.getCreatedBy());
        entity.setCarId(booking.getCarId());
        entity.setUserId(booking.getUserId());
        entity.setStatus(booking.getStatus());
        entity.setRentFrom(booking.getRentFrom());
        entity.setRentTo(booking.getRentTo());
        entity.setAmount(booking.getAmount());
        entity.setPaymentId(booking.getPaymentId());
        return entity;
    }

    public Booking toDomain(BookingEntity entity) {
        if (entity == null) {
            return null;
        }
        Booking booking = new Booking();
        booking.setId(entity.getId());
        booking.setCarId(entity.getCarId());
        booking.setUserId(entity.getUserId());
        booking.setStatus(entity.getStatus());
        booking.setRentFrom(entity.getRentFrom());
        booking.setRentTo(entity.getRentTo());
        booking.setCreatedAt(entity.getCreatedAt());
        booking.setUpdatedAt(entity.getUpdatedAt());
        booking.setCreatedBy(entity.getCreatedBy());
        booking.setAmount(entity.getAmount());
        booking.setPaymentId(entity.getPaymentId());

        return booking;
    }
}
