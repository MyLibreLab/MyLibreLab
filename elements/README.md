# Elements for MyLibreLab

Elements and legacy hardware drivers live here as Java sources (`src/*.java`) and definitions (`definition.def`, `driver.info`, icons, English docs).

During packaging (`./gradlew :mylibrelab-application:compileElements`, `createPortableApp`, or `createAppImage`), Gradle compiles `tools/*.java` and each element/driver's `src/*.java` into `application/build/compiled-elements/` so binary `.class` files stay out of version control.
