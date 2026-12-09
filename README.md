# Covoiturage gRPC — Projet SOA

> Trois services gRPC pour un système de covoiturage : `TrajetService`, `ReservationService` et `NotationService` (contrat `src/main/proto/covoiturage.proto`). Reservation appelle Trajet ; Notation appelle Reservation puis Trajet. Persistance MySQL.

## Technologies

- Java 8+
- Maven
- gRPC + Protocol Buffers
- MySQL (WAMP)
- NetBeans

## Installation

1. Démarrer WAMP (MySQL) et exécuter `sql/schema.sql` dans phpMyAdmin.
2. Si `root` a un mot de passe, définir les variables d'environnement `DB_URL`, `DB_USER`, `DB_PASS` (voir `Db.java`).
3. Ouvrir le projet dans NetBeans → *Clean and Build* (connexion internet requise pour Maven).

## Lancement

1. Exécuter `tn.iset.covoiturage.server.CovoiturageServer` (port **50051**).
2. Dans un 2e temps, exécuter `tn.iset.covoiturage.client.ClientConsole` : scénario complet avec cas d'erreur.

## Notes

- Codes d'erreur gRPC utilisés : `NOT_FOUND`, `FAILED_PRECONDITION` (trajet complet), `INVALID_ARGUMENT`, `ALREADY_EXISTS`.

## Auteur

**Omar Kochtane** — ISET Kélibia
