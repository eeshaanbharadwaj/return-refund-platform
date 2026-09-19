// Jenkins Pipeline for CAP-19 Return & Refund Platform
// Pipeline stages:
//   - 4 Java modules unit tested (backend excludes *IntegrationTest)
//   - Backend integration tests run against a live MongoDB 7.0 container
//   - Frontend: npm ci, test, lint, build
//   - Surefire reports archived for every module, even on failure
//   - Docker images built (tagged with commit SHA) after tests pass
//   - Images pushed to Nexus registry (main branch only)
//   - Kubernetes deployment via kubectl apply to k8s/ and k8s/monitoring/ (main branch only)

pipeline {
    agent any

    options {
        disableConcurrentBuilds()
        timestamps()
        timeout(time: 45, unit: 'MINUTES')
        buildDiscarder(logRotator(numToKeepStr: '20'))
        skipDefaultCheckout(false)
    }

    environment {
        JAVA_MODULES = 'backend,audit-service,notification-service,feedback-service'
        MONGO_CONTAINER_NAME = "mongo-ci-${env.BUILD_NUMBER}"
        MONGO_TEST_PORT = '27117'
        IMAGE_NAMESPACE = 'capsule'
        NEXUS_REGISTRY = 'localhost:8092'
        NEXUS_CREDENTIALS_ID = 'nexus-credentials'
        K8S_NAMESPACE = 'capsule'
    }

    stages {

        stage('Checkout & Metadata') {
            steps {
                checkout scm
                script {
                    // env.GIT_COMMIT is populated automatically by the Git plugin's
                    // checkout step; fall back to a direct git call if it is ever absent.
                    def resolvedSha = env.GIT_COMMIT?.trim()
                    if (!resolvedSha) {
                        resolvedSha = sh(script: 'git rev-parse HEAD', returnStdout: true).trim()
                    }
                    env.GIT_SHORT_SHA = resolvedSha.take(12)
                    echo "Building commit ${env.GIT_SHORT_SHA} (build #${env.BUILD_NUMBER})"
                }
            }
        }

        stage('Toolchain Check') {
            steps {
                sh '''
                    echo "--- Toolchain versions ---"
                    java -version
                    mvn -version
                    node --version
                    npm --version
                    docker version --format '{{.Server.Version}}'
                '''
            }
        }

        stage('Backend Unit Tests (4 modules)') {
            steps {
                script {
                    def modules = env.JAVA_MODULES.split(',')
                    for (m in modules) {
                        dir(m) {
                            echo "Running unit tests for module: ${m}"
                            if (m == 'backend') {
                                sh "mvn -B test -Dtest='!*IntegrationTest' -DfailIfNoTests=false"
                            } else {
                                sh 'mvn -B test -DfailIfNoTests=false'
                            }
                        }
                    }
                }
            }
            post {
                always {
                    script {
                        def modules = env.JAVA_MODULES.split(',')
                        for (m in modules) {
                            junit allowEmptyResults: true, testResults: "${m}/target/surefire-reports/*.xml"
                            archiveArtifacts artifacts: "${m}/target/surefire-reports/**", allowEmptyArchive: true
                        }
                    }
                }
            }
        }

        stage('Backend Integration Tests (MongoDB)') {
            steps {
                sh '''
                    docker rm -f ${MONGO_CONTAINER_NAME} 2>/dev/null || true
                    docker run -d --name ${MONGO_CONTAINER_NAME} -p ${MONGO_TEST_PORT}:27017 mongo:7.0

                    echo "Waiting for MongoDB to become healthy..."
                    for i in $(seq 1 30); do
                        if docker exec ${MONGO_CONTAINER_NAME} mongosh --eval "db.adminCommand({ ping: 1 })" --quiet >/dev/null 2>&1; then
                            echo "MongoDB is ready"
                            break
                        fi
                        sleep 2
                    done
                '''
                dir('backend') {
                    sh '''
                        export SPRING_DATA_MONGODB_URI=mongodb://localhost:${MONGO_TEST_PORT}/return_refund_ci
                        mvn -B test -Dtest='*IntegrationTest' -DfailIfNoTests=false
                    '''
                }
            }
            post {
                always {
                    sh 'docker rm -f ${MONGO_CONTAINER_NAME} 2>/dev/null || true'
                    junit allowEmptyResults: true, testResults: 'backend/target/surefire-reports/*.xml'
                    archiveArtifacts artifacts: 'backend/target/surefire-reports/**', allowEmptyArchive: true
                }
            }
        }

        stage('Frontend Validation') {
            steps {
                dir('frontend') {
                    sh '''
                        npm ci
                        npm run test
                        npm run lint
                        npm run build
                    '''
                }
            }
            post {
                always {
                    archiveArtifacts artifacts: 'frontend/dist/**', allowEmptyArchive: true
                }
            }
        }

        stage('Build Docker Images') {
            // Note: this is a simple Pipeline job (not Multibranch), so the
            // declarative `branch`/`changeRequest` when-conditions are not
            // applicable here (they always evaluate false and silently skip
            // the stage). We gate on the actual checked-out branch name
            // instead, resolved from the Git plugin's GIT_BRANCH variable.
            when {
                expression {
                    def branchRef = env.GIT_BRANCH ?: ''
                    return branchRef.endsWith('main')
                }
            }
            steps {
                script {
                    def services = ['backend', 'audit-service', 'notification-service', 'feedback-service', 'frontend']
                    for (svc in services) {
                        echo "Building image for ${svc}:${env.GIT_SHORT_SHA}"
                        sh "docker build -t ${IMAGE_NAMESPACE}/${svc}:${env.GIT_SHORT_SHA} -t ${IMAGE_NAMESPACE}/${svc}:build-${env.BUILD_NUMBER} ./${svc}"
                    }
                }
            }
        }

        stage('Push Images to Nexus') {
            when {
                expression {
                    def branchRef = env.GIT_BRANCH ?: ''
                    return branchRef.endsWith('main')
                }
            }
            steps {
                script {
                    def services = ['backend', 'audit-service', 'notification-service', 'feedback-service', 'frontend']
                    withCredentials([usernamePassword(credentialsId: env.NEXUS_CREDENTIALS_ID, usernameVariable: 'NEXUS_USER', passwordVariable: 'NEXUS_PASS')]) {
                        sh 'echo "$NEXUS_PASS" | docker login ${NEXUS_REGISTRY} -u "$NEXUS_USER" --password-stdin'
                        for (svc in services) {
                            def commitTag = "${env.NEXUS_REGISTRY}/${IMAGE_NAMESPACE}/${svc}:${env.GIT_SHORT_SHA}"
                            def buildTag = "${env.NEXUS_REGISTRY}/${IMAGE_NAMESPACE}/${svc}:build-${env.BUILD_NUMBER}"
                            sh """
                                docker tag ${IMAGE_NAMESPACE}/${svc}:${env.GIT_SHORT_SHA} ${commitTag}
                                docker tag ${IMAGE_NAMESPACE}/${svc}:build-${env.BUILD_NUMBER} ${buildTag}
                                docker push ${commitTag}
                                docker push ${buildTag}
                            """
                        }
                        sh 'docker logout ${NEXUS_REGISTRY}'
                    }
                }
            }
        }

        stage('Deploy to Kubernetes') {
            when {
                expression {
                    def branchRef = env.GIT_BRANCH ?: ''
                    return branchRef.endsWith('main')
                }
            }
            steps {
                script {
                    // Set this before any cluster mutation so the pipeline-level
                    // failure handler can roll back even if apply fails halfway.
                    env.K8S_DEPLOYMENT_ATTEMPTED = 'true'
                    env.K8S_DEPLOYMENT_STATUS = 'pending'
                    env.K8S_HEALTH_VERIFIED = 'false'

                    // Map service name -> deployment manifest filename
                    // The manifest filenames don't follow a uniform pattern, so we map explicitly
                    def deploymentFiles = [
                        'backend':              'backend-deployment.yaml',
                        'audit-service':        'audit-deployment.yaml',
                        'notification-service':  'notification-deployment.yaml',
                        'feedback-service':      'feedback-deployment.yaml',
                        'frontend':             'frontend-deployment.yaml'
                    ]

                    // Update deployment manifests to reference the just-pushed image tags
                    for (entry in deploymentFiles) {
                        def svc = entry.key
                        def file = entry.value
                        def fullImage = "${env.NEXUS_REGISTRY}/${IMAGE_NAMESPACE}/${svc}:${env.GIT_SHORT_SHA}"
                        sh """
                            sed -i 's|image:.*${svc}.*|image: ${fullImage}|' k8s/deployments/${file}
                        """
                    }

                    withCredentials([file(credentialsId: 'kubeconfig-credentials', variable: 'KUBECONFIG')]) {
                        // Apply base application manifests
                        sh '''
                            echo "Deploying base application manifests..."
                            kubectl apply -f k8s/secrets/
                            kubectl apply -f k8s/configmaps/
                            kubectl apply -f k8s/deployments/
                            kubectl apply -f k8s/services/
                            kubectl apply -f k8s/hpa/
                        '''

                        // Apply monitoring stack manifests
                        sh '''
                            echo "Deploying monitoring stack..."
                            kubectl apply -f k8s/monitoring/
                        '''

                        // Verify rollout status for each deployment
                        // Names match the metadata.name in each deployment manifest
                        sh '''
                            echo "Verifying deployment rollouts..."
                            kubectl rollout status deployment/backend -n ${K8S_NAMESPACE} --timeout=120s
                            kubectl rollout status deployment/frontend -n ${K8S_NAMESPACE} --timeout=120s
                            kubectl rollout status deployment/audit-service -n ${K8S_NAMESPACE} --timeout=120s
                            kubectl rollout status deployment/notification-service -n ${K8S_NAMESPACE} --timeout=120s
                            kubectl rollout status deployment/feedback-service -n ${K8S_NAMESPACE} --timeout=120s
                        '''
                    }

                    env.K8S_DEPLOYMENT_STATUS = 'deployed'
                }
            }
        }

        stage('Verify Kubernetes Health') {
            when {
                expression {
                    def branchRef = env.GIT_BRANCH ?: ''
                    return branchRef.endsWith('main') && env.K8S_DEPLOYMENT_STATUS == 'deployed'
                }
            }
            steps {
                script {
                    withCredentials([file(credentialsId: 'kubeconfig-credentials', variable: 'KUBECONFIG')]) {
                        // The four application services expose actuator liveness
                        // and readiness probes in their Kubernetes deployments.
                        sh '''
                            set -eu
                            echo "Verifying application health in namespace ${K8S_NAMESPACE}..."
                            for deployment in backend audit-service notification-service feedback-service; do
                                echo "--- ${deployment}: rollout ---"
                                kubectl rollout status deployment/${deployment} -n ${K8S_NAMESPACE} --timeout=120s
                                echo "--- ${deployment}: available ---"
                                kubectl wait --for=condition=available deployment/${deployment} -n ${K8S_NAMESPACE} --timeout=120s
                            done
                            echo "All four application deployments passed Kubernetes health verification."
                        '''
                    }
                    env.K8S_HEALTH_VERIFIED = 'true'
                }
            }
        }
    }

    post {
        success {
            echo "Pipeline succeeded for commit ${env.GIT_SHORT_SHA}"
        }
        failure {
            script {
                if (env.K8S_DEPLOYMENT_ATTEMPTED == 'true' && env.K8S_HEALTH_VERIFIED != 'true') {
                    currentBuild.description = 'KUBERNETES ROLLBACK: deploy/health verification failure'
                    echo '!!! KUBERNETES ROLLBACK TRIGGERED: deploy or health verification failed. !!!'
                    echo '!!! The build remains FAILED; rollback activity is recorded below. !!!'

                    withCredentials([file(credentialsId: 'kubeconfig-credentials', variable: 'KUBECONFIG')]) {
                        // Roll back every deployment touched by the deploy stage.
                        // The four application deployments are the health-gated set;
                        // frontend is included because it is applied in the same change.
                        sh '''
                            set +e
                            rollback_failed=0
                            echo "!!! ROLLBACK START: namespace=${K8S_NAMESPACE} !!!"

                            for deployment in backend audit-service notification-service feedback-service frontend; do
                                echo "Rolling back deployment/${deployment}..."
                                kubectl rollout undo deployment/${deployment} -n ${K8S_NAMESPACE}
                                if [ $? -ne 0 ]; then
                                    echo "!!! ROLLBACK UNDO FAILED: deployment/${deployment} !!!"
                                    rollback_failed=1
                                fi
                            done

                            echo "Confirming rollback rollout status..."
                            for deployment in backend audit-service notification-service feedback-service frontend; do
                                kubectl rollout status deployment/${deployment} -n ${K8S_NAMESPACE} --timeout=120s
                                if [ $? -ne 0 ]; then
                                    echo "!!! ROLLBACK VERIFICATION FAILED: deployment/${deployment} !!!"
                                    rollback_failed=1
                                fi
                            done

                            if [ "$rollback_failed" -ne 0 ]; then
                                echo "!!! ROLLBACK FAILED: inspect Kubernetes history immediately. !!!"
                                exit 1
                            fi

                            echo "!!! ROLLBACK COMPLETED AND VERIFIED. BUILD INTENTIONALLY FAILED. !!!"
                            exit 1
                        '''
                    }
                } else {
                    echo "Pipeline failed before a Kubernetes deployment was attempted."
                }
            }
        }
        always {
            sh 'docker rm -f ${MONGO_CONTAINER_NAME} 2>/dev/null || true'
        }
    }
}
