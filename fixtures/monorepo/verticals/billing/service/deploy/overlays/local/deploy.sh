#!/usr/bin/env bash
# Run billing in the local cluster of pyahu.yaml with its own manifests (local development guide, step 11): build
# the jar, put it in the layers of the local image, push it to the stack's registry under a new tag, then apply the
# overlay as every environment is applied: prerequisites, the migration, then the service.
set -euo pipefail

overlay=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)
deploy=$(cd -- "$overlay/../.." && pwd)
root=$(cd -- "$deploy/../../../.." && pwd)
context=k3d-monorepo
image=localhost:5111/billing:local-$(date +%Y%m%d%H%M%S)
layers=$(mktemp -d)
work=$(mktemp -d)
trap 'rm -rf "$layers" "$work"' EXIT

cd "$root"
./gradlew :billing:bootJar --console=plain --quiet
java -Djarmode=tools -jar verticals/billing/service/build/libs/billing-0.1.0.jar extract --layers \
  --application-filename application.jar --destination "$layers"
docker build --quiet -f "$overlay/Dockerfile" -t "$image" "$layers" > /dev/null
docker push --quiet "$image"
# Only the last image stays on the laptop: earlier tags share every layer but the application's.
for old in $(docker image ls "localhost:5111/billing" --format '{{.Tag}}'); do
  test "localhost:5111/billing:$old" = "$image" || docker image rm --force "localhost:5111/billing:$old" > /dev/null
done

# A copy of deploy/ names the new image, so the repository stays as it is.
cp -R "$deploy" "$work/deploy"
(cd "$work/deploy/overlays/local" && kustomize edit set image "billing=$image")
bash "$work/deploy/apply.sh" --context "$context" local release
echo "billing runs in $context: kubectl --context $context -n monorepo-dev port-forward svc/billing 18080:8080"
