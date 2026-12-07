package vn.datsan.backend.notification.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import vn.datsan.backend.notification.entity.BookingReminder;

public interface BookingReminderRepository extends JpaRepository<BookingReminder, BookingReminder.Key> {
}
