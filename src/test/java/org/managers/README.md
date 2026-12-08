Run the complete suite with `./gradlew test` and the build with `./gradlew build`.
For separate tasks, use `./gradlew unitTest integrationTest`. Real SQLite/HTTP
regression tests for HW8 c/d are MissionBriefStoreIntegrationTest and
MissionBriefNotificationsIntegrationTest; Mockito tests isolate the shared
controller/editor/JDBC and recipient-inbox boundaries.
