# Home Repair Service Hub

Spring Boot Lab 02: customer profiles and the repair requests that belong to them. One customer can own many repair requests, and every request belongs to an existing customer.

Built with Spring Boot 4.1, Spring Data JPA, Bean Validation and H2 or PostgreSQL. Provider accounts, quotes, booking, private addresses, job tracking, authentication, pagination and a global error handler are left for later labs, as the brief specifies.

## Setup

You need JDK 17 or later. The Maven wrapper downloads Maven for you.

From the project folder:

```sh
./mvnw spring-boot:run      # Windows: mvnw.cmd spring-boot:run
```

The API starts at `http://localhost:8080`.

## Database

By default, data is stored in an H2 file at `./data/homerepair.mv.db`, so records survive a restart. There is nothing to install. To start again with an empty database, stop the app and delete the `data` folder.

To use PostgreSQL, create an empty database and set these variables before starting the app:

```sh
export DB_URL=jdbc:postgresql://localhost:5432/homerepair
export DB_USER=your_user
export DB_PASSWORD=your_password
./mvnw spring-boot:run
```

Hibernate creates the tables on first start:

| Table | Contents |
| --- | --- |
| `customer_profiles` | Name, contact email (unique) and description |
| `customer_profile_tags` | One row per area tag |
| `repair_requests` | Title, description and `owner_id`, a required foreign key to `customer_profiles` |
| `repair_request_tags` | One row per repair category tag |

## Endpoints

| Method | Customer profiles | Repair requests | Success |
| --- | --- | --- | --- |
| POST | `/api/profiles` | `/api/listings` | 201 |
| GET | `/api/profiles` | `/api/listings` | 200 |
| GET | `/api/profiles/{id}` | `/api/listings/{id}` | 200 |
| PUT | `/api/profiles/{id}` | `/api/listings/{id}` | 200 |
| PATCH | `/api/profiles/{id}` | `/api/listings/{id}` | 200 |
| GET | `/api/profiles/search?tag=...` | `/api/listings/search?tag=...` | 200 |
| GET | | `/api/listings/by-owner/{ownerId}` | 200 |

Lists and searches with no matches return `[]`.

| Error | When |
| --- | --- |
| 400 | A field is missing or invalid, the JSON is malformed, an ID is not a number, or the search tag is blank |
| 404 | The profile, repair request or owner does not exist |
| 409 | Another profile already uses the contact email, ignoring case |

Errors use Spring Boot's default JSON body, with the reason in `message`. Validation errors also list the failing fields in `errors`.

### Example

These commands assume an empty database, so both new records get ID 1.

```sh
# Create a customer
curl -X POST localhost:8080/api/profiles -H 'Content-Type: application/json' -d '{
  "name": "Sam Patel", "email": "sam@example.test",
  "description": "Customer in North District", "tags": ["north-district"]}'
# 201 {"id":1,"name":"Sam Patel","email":"sam@example.test","description":"Customer in North District","tags":["north-district"]}

# Create a repair request under that profile
curl -X POST localhost:8080/api/listings -H 'Content-Type: application/json' -d '{
  "title": "Leaking kitchen tap", "description": "Kitchen tap leaks at the base",
  "tags": ["plumbing"], "ownerId": 1}'
# 201 {"id":1,"title":"Leaking kitchen tap","description":"Kitchen tap leaks at the base","tags":["plumbing"],"ownerId":1}

# Find each record by tag, in any case
curl 'localhost:8080/api/profiles/search?tag=North-District'
curl 'localhost:8080/api/listings/search?tag=PLUMBING'

# Find the repair request through its owner
curl localhost:8080/api/listings/by-owner/1

# Change one field and keep the rest
curl -X PATCH localhost:8080/api/listings/1 -H 'Content-Type: application/json' -d '{"title": "Dripping kitchen tap"}'

# Replace every editable field
curl -X PUT localhost:8080/api/listings/1 -H 'Content-Type: application/json' -d '{
  "title": "Leaking kitchen tap", "description": "Tap leaks at the base and handle", "tags": [], "ownerId": 1}'
```

## DTO decisions

Each resource has its own create, replace, patch and response DTO. Controllers only see DTOs. The services map them to and from entities.

| Resource | Field | Limit |
| --- | --- | --- |
| Profile | `name` | 120 characters |
| Profile | `email` | Valid email, 254 characters |
| Profile | `description` | 2000 characters, including the general service area |
| Repair request | `title` | 200 characters |
| Repair request | `description` | 2000 characters |
| Repair request | `ownerId` | The customer ID, which must belong to an existing profile |
| Both | `tags` | List of strings, 50 characters each |

- **Create** requires every field except `tags`, which defaults to `[]`.
- **Replace (PUT)** requires every field, including `tags`. Leaving `tags` out returns 400 instead of silently clearing them. Send `[]` to clear them.
- **Patch** changes only the supplied fields. **An explicit `null` is treated the same as a missing field, so the stored value stays.** No field can be null in the database, so `null` never means "clear". Send `[]` to clear tags. Blank text returns 400.
- **Response** contains the ID and the fields above. A repair request returns `ownerId`, not the whole profile.
- IDs are generated by the database. An `id` in a request body is ignored.
- Emails are stored in lower case, so the database's unique constraint also blocks emails that differ only by case.
- Tags keep the case they were entered in. Surrounding spaces are trimmed, and repeats that differ only by case are dropped. Search matches the complete tag and ignores case.

## Verification

```sh
./mvnw package            # builds the app and runs the integration tests
python3 checks/verify.py  # runs the packaged app over HTTP (needs Python 3)
```

To use the Postman collection, start the app with an empty database, import `postman/home-repair.postman_collection.json` and run its folders in order.

Results on 23 December 2026, using H2 and JDK 24:

| Check | Result |
| --- | --- |
| Integration tests | 41 passed |
| `checks/verify.py` | 12 checks passed |
| Postman collection, run with Newman | 26 requests, 59 assertions passed |

| Requirement | Covered by |
| --- | --- |
| Create, list, retrieve, replace, patch and search both resources | Integration tests, Postman |
| GET responses contain only DTO fields | Integration tests, Postman |
| Patching one field preserves the rest, and `null` changes nothing | Integration tests, Postman |
| Mixed-case tag search, partial tags and no results | Integration tests, Postman |
| Invalid input, missing records and duplicate emails | Integration tests, Postman |
| Owner lookup for an existing owner, an owner with no requests and an unknown owner | Integration tests, Postman |
| Records survive a restart | `checks/verify.py` |
| 16 simultaneous creates with one email: one succeeds, the rest get 409 | `checks/verify.py` |

PostgreSQL is configured but was not part of this test run.
