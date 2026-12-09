CREATE DATABASE IF NOT EXISTS covoiturage CHARACTER SET utf8mb4;
USE covoiturage;

CREATE TABLE IF NOT EXISTS trajet (
  id INT AUTO_INCREMENT PRIMARY KEY,
  conducteur VARCHAR(100) NOT NULL,
  depart VARCHAR(100) NOT NULL,
  destination VARCHAR(100) NOT NULL,
  date_heure VARCHAR(40) NOT NULL,
  places_total INT NOT NULL,
  places_dispo INT NOT NULL,
  prix DOUBLE NOT NULL
);

CREATE TABLE IF NOT EXISTS reservation (
  id INT AUTO_INCREMENT PRIMARY KEY,
  trajet_id INT NOT NULL,
  passager VARCHAR(100) NOT NULL,
  statut VARCHAR(20) NOT NULL DEFAULT 'CONFIRMEE',
  FOREIGN KEY (trajet_id) REFERENCES trajet(id)
);

CREATE TABLE IF NOT EXISTS note (
  id INT AUTO_INCREMENT PRIMARY KEY,
  reservation_id INT NOT NULL UNIQUE,
  conducteur VARCHAR(100) NOT NULL,
  note INT NOT NULL,
  commentaire VARCHAR(255),
  FOREIGN KEY (reservation_id) REFERENCES reservation(id)
);
