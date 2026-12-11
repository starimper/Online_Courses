# HTTP demo collection

`online-courses.http` is a REST Client collection for the required local demo. It works with the VS Code REST Client extension and IntelliJ HTTP Client. Run Compose first, execute the three login requests, and paste each returned `accessToken` into the matching variable at the top of the file.

The collection covers public catalog access, authentication, an unauthenticated 401 check, successful enrollment and payment, cancellation and refund, student payment history, teacher course access, and administrator payment search. The final request demonstrates a declined payment on the seeded single-seat course; use a fresh database or a student who has not already used that course.

The default credentials match the local-only defaults in `.env.example`. If you changed the `DEMO_*_PASSWORD` values in `.env`, update the variables in the collection before running it. Never commit real credentials or access tokens.
