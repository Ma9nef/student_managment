# Student Management API

A Spring Boot REST API for managing students, departments, and course enrollments. The application uses MySQL for persistence and exposes Swagger UI for exploring the API. This repository also contains a Jenkins pipeline that builds, tests, publishes, and deploys the app to a local Minikube cluster.

```text
GitHub main
  → Jenkins: checkout → Maven tests and JAR → SonarQube Quality Gate
  → Docker Hub: publish the image with a Git commit tag
  → Minikube: deploy the exact image digest and wait for readiness
```

## Build and test

Use a Java 17 JDK. Run these commands from the repository root:

```bash
bash ./mvnw clean verify
```

The build runs JUnit, Mockito, and MockMvc tests. The Spring context test uses the H2 test profile, so the test suite can run without the local MySQL server. A successful build produces:

| Output | Location |
| --- | --- |
| Executable Spring Boot JAR | `target/student-management-0.0.1-SNAPSHOT.jar` |
| JUnit reports | `target/surefire-reports/` |
| JaCoCo coverage report | `target/site/jacoco/index.html` and `target/site/jacoco/jacoco.xml` |

To run a single controller test class:

```bash
bash ./mvnw -Dtest=DepartmentControllerTest test
```

## Run locally with Docker Compose

Install Docker Engine and the Docker Compose plugin. Compose starts the application and a separate MySQL container. Use this configuration for local development.

```bash
bash ./mvnw clean verify
docker build -f dockerfile -t student-app .
docker compose up -d --no-build
docker compose ps
```

The Dockerfile name is lowercase. The Compose app listens on host port **8089**, and MySQL is mapped to host port **3307**. MySQL may need a moment to initialize on the first run.

- [Swagger UI](http://localhost:8089/swagger-ui/index.html) lets you try the API.
- [Health endpoint](http://localhost:8089/actuator/health) should report `UP`.
- [Student list](http://localhost:8089/students/getAllStudents) should return a JSON array. An empty database returns `[]`.

Use `docker compose logs --tail=50 mysql student-app` to inspect startup errors. Use `docker compose down` to stop both services while keeping the database volume.

### API routes

| Resource | List | Get by ID | Create | Update | Delete |
| --- | --- | --- | --- | --- | --- |
| Students | `GET /students/getAllStudents` | `GET /students/getStudent/{id}` | `POST /students/createStudent` | `PUT /students/updateStudent` | `DELETE /students/deleteStudent/{id}` |
| Departments | `GET /Department/getAllDepartment` | `GET /Department/getDepartment/{id}` | `POST /Department/createDepartment` | `PUT /Department/updateDepartment` | `DELETE /Department/deleteDepartment/{id}` |
| Enrollments | `GET /Enrollment/getAllEnrollment` | `GET /Enrollment/getEnrollment/{id}` | `POST /Enrollment/createEnrollment` | `PUT /Enrollment/updateEnrollment` | `DELETE /Enrollment/deleteEnrollment/{id}` |

Create requests leave the resource ID out. Update requests include the resource ID in the JSON body. Relationships use nested ID references, such as `"department": {"idDepartment": 1}`.

## Set up the Minikube environment

This lab uses Minikube with the Docker driver and deploys the app and MySQL to the `devops` namespace. Start the cluster and create the namespace once:

```bash
minikube start --driver=docker
kubectl --context=minikube get nodes
kubectl --context=minikube create namespace devops
```

Create these two Secrets in `devops` before applying the manifests:

| Secret | Type and contents |
| --- | --- |
| `regcred` | A Docker registry Secret for Docker Hub with read access to `manef99/student-management-ci-cd`. See the [Kubernetes private registry guide](https://kubernetes.io/docs/tasks/configure-pod-container/pull-image-private-registry/). |
| `mysql-init` | An Opaque Secret with `MYSQL_DATABASE=studentdb`, `MYSQL_USER=student_app`, a generated `MYSQL_PASSWORD`, and a separate generated `MYSQL_ROOT_PASSWORD`. Spring reads the app user and password from this same Secret. |

For a fresh cluster, you can create `mysql-init` without printing the passwords:

```bash
(
  root_password=$(openssl rand -hex 24) || exit 1
  app_password=$(openssl rand -hex 24) || exit 1
  printf 'MYSQL_ROOT_PASSWORD=%s\nMYSQL_DATABASE=studentdb\nMYSQL_USER=student_app\nMYSQL_PASSWORD=%s\n' \
    "$root_password" "$app_password" |
    kubectl --context=minikube -n devops create secret generic mysql-init --from-env-file=/dev/stdin
)
```

The MySQL image uses these variables when initializing an empty volume. Updating the Secret alone does not change passwords in an existing database. Keep credential values out of Git.

```bash
kubectl --context=minikube apply -f mysql-deployment.yaml
kubectl --context=minikube -n devops rollout status deployment/mysql --timeout=5m
kubectl --context=minikube -n devops exec deployment/mysql -- \
  sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" mysql -h 127.0.0.1 -u "$MYSQL_USER" "$MYSQL_DATABASE" -e "SELECT 1;"'

kubectl --context=minikube apply -f configmap.yaml -f spring-deployment.yaml
kubectl --context=minikube -n devops rollout status deployment/spring-deployment --timeout=5m
```

If the SQL check runs during MySQL initialization, wait a moment and retry. The Spring manifest's image must exist in a registry the cluster can access. It currently names the lab's private image. Use an image you can pull if you reproduce the setup with your own registry.

## Configure Jenkins and SonarQube

This lab runs Jenkins on **8081** and SonarQube on **9000**. The Jenkins agent needs Java 17, Git, access to Docker, and `kubectl`. The Java 17 path in [Jenkinsfile](Jenkinsfile) is the Ubuntu path used for this lab. Jenkins itself can run with its own supported Java runtime.

1. Create a SonarQube project with key `student-management` and generate a project analysis token. Install the **SonarQube Scanner** Jenkins plugin and configure a server named `sonarqube-local` at `http://localhost:9000` if Jenkins and SonarQube share the same host. Store the token as **Secret text** and select it in that server configuration.
2. Add the Jenkins credentials below. For the Minikube credential, use a dedicated service account in `devops` with `get`, `list`, `watch`, and `patch` permissions scoped to `deployments.apps/spring-deployment`. The kubeconfig needs the Minikube API address, its CA, and the account's token. Renew the token and replace the credential when it expires.
3. Create a Pipeline job using **Pipeline script from SCM** with Git, this repository's HTTPS URL, branch `*/main`, and script path `Jenkinsfile`. Update `IMAGE_REPOSITORY` if you use a different registry repository.
4. Start SonarQube and Minikube, then click **Build Now**. The job uploads JaCoCo coverage to SonarQube and waits for the Quality Gate before publishing and deploying the image.

| Jenkins credential ID | Kind | Purpose |
| --- | --- | --- |
| `docker-hub-cred` | Username with password | Docker Hub username and an access token with write access. |
| `minikube-deploy-kubeconfig` | Secret file | Scoped kubeconfig for the existing Spring Deployment. |

Jenkins publishes a 12-character Git commit tag and deploys the `sha256` digest reported by Docker Hub. The deployment stage updates the live Spring image and waits for readiness. Apply configuration changes in the Kubernetes YAML separately. Before reapplying `spring-deployment.yaml`, check its image reference so you preserve the release you intend to run.

## Verify a release and roll back

Check the Pod's readiness and compare its image reference with the digest in the Jenkins console:

```bash
kubectl --context=minikube -n devops get pods -l app=spring-app \
  -o custom-columns='POD:.metadata.name,READY:.status.containerStatuses[0].ready,IMAGE:.spec.containers[0].image'

kubectl --context=minikube -n devops port-forward service/spring-service 8083:8080
```

Keep the port-forward terminal open and check [health](http://localhost:8083/actuator/health) for `UP` and [the student list](http://localhost:8083/students/getAllStudents) for a JSON array. The Minikube database is separate from the Compose database, so it may be empty.

To restore a known-good release, inspect the revision history and choose a revision by its image reference:

```bash
kubectl --context=minikube -n devops rollout history deployment/spring-deployment
kubectl --context=minikube -n devops rollout history deployment/spring-deployment --revision=REVISION
kubectl --context=minikube -n devops rollout undo deployment/spring-deployment --to-revision=REVISION
kubectl --context=minikube -n devops rollout status deployment/spring-deployment --timeout=2m
```

Replace `REVISION` with the chosen number. Reopen the port forward if it disconnected and repeat the health and student-list checks. The rollback restores the Spring Pod template. MySQL data and schema changes require their own recovery plan.

## Monitoring files

The app exposes Prometheus metrics at `/actuator/prometheus`. [prometheus.yaml](prometheus.yaml) and [prometheus-config.yaml](prometheus-config.yaml) contain an optional Prometheus deployment and scrape configuration. The Jenkins pipeline deploys the Spring app.
