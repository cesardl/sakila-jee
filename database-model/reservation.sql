-- Short-lived holds on a copy, between "I want this DVD" and "confirmed and paid".
--
-- Not part of stock Sakila, so it lives here instead of in the vendored scripts. Runs after
-- them; safe to run again on an existing database.
--
-- A hold is active while rental_id IS NULL and expires_at is in the future. Expired rows are
-- simply ignored, so nothing has to clean them up. "One active hold per copy" depends on the
-- clock and cannot be a UNIQUE key: ReservationBusinessImpl enforces it with row locks.
CREATE TABLE IF NOT EXISTS reservation (
  reservation_id INT UNSIGNED NOT NULL AUTO_INCREMENT,
  inventory_id MEDIUMINT UNSIGNED NOT NULL,
  customer_id SMALLINT UNSIGNED NOT NULL,
  staff_id TINYINT UNSIGNED NOT NULL,
  expires_at DATETIME NOT NULL,
  rental_id INT DEFAULT NULL,
  last_update TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (reservation_id),
  UNIQUE KEY idx_unique_rental (rental_id),
  KEY idx_fk_inventory_id (inventory_id),
  KEY idx_fk_customer_id (customer_id),
  KEY idx_fk_staff_id (staff_id),
  CONSTRAINT fk_reservation_inventory FOREIGN KEY (inventory_id) REFERENCES inventory (inventory_id) ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT fk_reservation_customer FOREIGN KEY (customer_id) REFERENCES customer (customer_id) ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT fk_reservation_staff FOREIGN KEY (staff_id) REFERENCES staff (staff_id) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT fk_reservation_rental FOREIGN KEY (rental_id) REFERENCES rental (rental_id) ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB;
