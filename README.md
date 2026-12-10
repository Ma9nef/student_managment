# Student Management API

A Spring Boot REST API for managing students, departments, and course enrollments. The application uses MySQL for persistence and exposes Swagger UI for exploring the API. This repository also contains a Jenkins pipeline that builds, tests, publishes, and deploys the app to a local Minikube cluster. Prometheus and Grafana provide runtime monitoring in that cluster.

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

## Monitor the app with Prometheus and Grafana

Spring Boot exposes Micrometer metrics at `/actuator/prometheus`. Prometheus scrapes the Spring Service every 15 seconds under the job `spring-backend`. Grafana queries those metrics to show JVM, database connection pool, and HTTP statistics.

### Deploy Prometheus

Run these from the repository root with the Spring Deployment ready in Minikube. Create the namespace once, then apply the [scrape configuration](prometheus-config.yaml) and [Prometheus resources](prometheus.yaml).

```bash
kubectl --context=minikube create namespace monitoring
kubectl --context=minikube apply -f prometheus-config.yaml -f prometheus.yaml
kubectl --context=minikube -n monitoring rollout status deployment/prometheus --timeout=5m
```

If the namespace already exists, continue with `apply`. To open Prometheus in your browser, keep this port forward running in its own terminal:

```bash
kubectl --context=minikube -n monitoring port-forward service/prometheus-service 9090:9090
```

Open [Prometheus Targets](http://localhost:9090/targets) and confirm that `spring-backend` shows **UP**. In the [query page](http://localhost:9090/query), `up{job="spring-backend"}` should return `1`. If the target shows **DOWN**, check **Last Error** and confirm the Spring Pod is ready in `devops`.

### Run Grafana and connect Prometheus

```bash
kubectl --context=minikube -n monitoring create deployment grafana --image=grafana/grafana --port=3000
kubectl --context=minikube -n monitoring rollout status deployment/grafana --timeout=5m
kubectl --context=minikube -n monitoring port-forward deployment/grafana 3000:3000
```

Create the Deployment once. Keep the port-forward terminal open, then open [Grafana](http://localhost:3000/). On the first login, use `admin` for both fields and change the password when prompted.

1. Go to **Connections → Data sources → Add new data source** and choose **Prometheus**.
2. Set **Prometheus server URL** to `http://prometheus-service.monitoring.svc.cluster.local:9090` and click **Save & test**. Grafana uses the Service inside the cluster, independently of the Prometheus port forward.
3. In **Explore**, select Prometheus and run `up{job="spring-backend"}`. A result of `1` verifies the connection all the way from Grafana to Spring's scrape target.

This lab deployment uses Grafana's default local storage inside the container. Settings and imported dashboards can be lost when Kubernetes replaces the Pod.

### Import the Spring Boot dashboard and check HTTP metrics

1. In Grafana, open **Dashboards → New → Import**, enter dashboard ID **20727**, and click **Load**. [Spring Boot 3.x Statistics template](https://grafana.com/grafana/dashboards/20727-spring-boot-3-x-statistics/)
2. In **DS_PROMETHEUS**, select your Prometheus data source and click **Import**. If needed, select `spring-service.devops.svc.cluster.local:8080` in the **Instance** filter.
3. Open **HTTP Statistics**. With the [Spring port forward](#verify-a-release-and-roll-back) running, reload the [student list](http://localhost:8083/students/getAllStudents) a few times. Wait for the next scrape and refresh Grafana. Look for `GET [200] - /students/getAllStudents` in **Request Count** and **Response Time**.

If the HTTP panels are empty, check the raw request counter in Grafana **Explore**. A value confirms Prometheus has samples for the endpoint. Panels that calculate a rate need at least two samples.

```promql
http_server_requests_seconds_count{job="spring-backend", uri="/students/getAllStudents"}
```
