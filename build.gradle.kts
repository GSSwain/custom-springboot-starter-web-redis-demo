plugins {
    // ONE single version controls Spring Boot, BOM, Protobuf, quality gates, and every starter:
    id("io.github.gsswain.starters.spring-boot-app") version "4.2.0.15.20261214"
}

group = "io.github.gsswain.demo"
version = "1.0.0"

dependencies {
    // ZERO version numbers — managed automatically by springboot-starters-bom
    // (springboot-starter-core is added automatically by the convention plugin)
    implementation("io.github.gsswain.starters:springboot-starter-web")
    implementation("io.github.gsswain.starters:springboot-starter-redis")

    testImplementation("io.github.gsswain.starters:springboot-starter-web-test")
    testImplementation("io.github.gsswain.starters:springboot-starter-redis-test")
}

pitest {
    targetClasses.set(setOf("io.github.gsswain.demo.*"))
}
