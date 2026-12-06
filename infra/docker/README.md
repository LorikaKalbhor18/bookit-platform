# Local infrastructure

Everything the services need to run on your laptop.

| Container | What | URL / port |
|-----------|------|------------|
| postgres | PostgreSQL 16 with `auth_db`, `event_db`, `booking_db`, `payment_db` | `localhost:5433` (5432 is taken by a local PostgreSQL) |
| redis | Redis 7 (seat holds, rate limiting) | `localhost:6379` |
| kafka | Kafka 3.9 in KRaft mode (no ZooKeeper) | `localhost:9092` from your laptop, `kafka:29092` from containers |
| kafka-init | Creates the 5 topics, then exits | — |
| kafka-ui | Browse topics and messages | http://localhost:8090 |
| mailpit | Fake email inbox | http://localhost:8025 (SMTP on 1025) |

## Run

```bash
cd infra/docker
cp .env.example .env        # first time only; set a password
docker compose up -d
docker compose ps           # all should be "healthy" or "running"; kafka-init "exited (0)"
```

## Check it works

```bash
docker exec -it bookit-postgres psql -U bookit -d postgres -c '\l'          # lists the 4 databases
docker exec -it bookit-redis redis-cli ping                      # PONG
docker logs bookit-kafka-init                                    # lists the 5 topics
```

Then open Kafka UI at http://localhost:8090, where you should see 5 topics with 3 partitions each.

## Stop

```bash
docker compose down        # keeps data
docker compose down -v     # deletes data too (databases are re-created on next start)
```
