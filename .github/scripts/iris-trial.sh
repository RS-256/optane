#!/usr/bin/env bash
set -euo pipefail
version=$1
run="versions/$version/build/clientTerrain"
if [[ "$2" == verify ]]; then
  python3 - "$version" "$run" <<'PY'
import csv, pathlib, sys
version, root = sys.argv[1:]
file, = (pathlib.Path(root) / 'debug/optane').glob('*-record.csv')
assert 'Iris active=1 pack=OptaneTrial' in file.with_suffix('.txt').read_text()
rows = list(csv.DictReader(file.open()))
assert len(rows) >= 8 and all(r['iris_active'] == '1' and r['terrain_supported'] == '0' for r in rows)
print(f'### Iris {version} ({len(rows)} frames)')
for name in ('begin','shadow_map','shadow_comp','prepare','solid','cutout','translucent','entity_submit','features',
             'hand_depth','translucent_depth','deferred','composite','final'):
    key = 'iris_' + name
    cpu = sum(int(r[key+'_cpu_ns']) > 0 for r in rows)
    gpu = sum(int(r[key+'_gpu_ns']) > 0 for r in rows)
    print(f'- {name} CPU {cpu}, GPU {gpu}')
    assert cpu, name
    if name in ('shadow_map', 'solid', 'composite', 'final'):
        assert gpu, name
PY
  exit
fi
dir="build/iris-test/$version"
mkdir -p "$dir/libs" "$run/config" "$run/shaderpacks/OptaneTrial/shaders"
case "$version" in
  1.21.11)
    path=fDpuVzVr/iris-fabric-1.10.7%2Bmc1.21.11.jar
    checksum=B009A07ECBDF3EB510B4ACACBB435E058406DDBABCC4F1A5EFEACAD154CD26777474DCF4A2B5A3A92644B150F047977ADA5687A9D9172132FBE6D3D036961B7E ;;
  26.4.1)
    path=nBF8yX1c/iris-fabric-1.12.5%2Bmc26.4.1.jar
    checksum=3B5E22F800751527DC4AEC523B63CEE8F227DE561F191B639A82FC82439A53E3A6BFC3BE9388C811511076C61744489E3C9D273C5C954F4EE3C70C81D5C0E0A2 ;;
  *) exit 2 ;;
esac
curl -fsSL --retry 3 "https://cdn.modrinth.com/data/YL57xq9U/versions/$path" -o "$dir/iris.jar"
echo "$checksum  $dir/iris.jar" | sha512sum -c -
unzip -jo "$dir/iris.jar" 'META-INF/jars/antlr*.jar' 'META-INF/jars/glsl*.jar' 'META-INF/jars/jcpp*.jar' -d "$dir/libs"
printf 'enableShaders=true\nshaderPack=OptaneTrial\ndisableUpdateMessage=true\n' > "$run/config/iris.properties"
cd "$run/shaderpacks/OptaneTrial/shaders"
# Original minimal fixture. Force shadow sampling and multiple independent fullscreen stages.
for stage in shadow gbuffers_basic deferred composite final; do
  cat > "$stage.vsh" <<'GLSL'
#version 330 compatibility
out vec2 uv;
void main() {
    gl_Position = ftransform();
    uv = gl_MultiTexCoord0.xy;
}
GLSL
done
cat > shadow.fsh <<'GLSL'
#version 330 compatibility
const int shadowMapResolution = 256;
const float shadowDistance = 32.0;
void main() { gl_FragData[0] = vec4(1.0); }
GLSL
cp shadow.fsh gbuffers_basic.fsh
cat > composite.fsh <<'GLSL'
#version 330 compatibility
in vec2 uv;
uniform sampler2D colortex0;
uniform sampler2D shadowtex0;
void main() {
    gl_FragData[0] = texture(colortex0, uv) * (0.9 + 0.1 * texture(shadowtex0, uv).r);
}
GLSL
cp composite.fsh deferred.fsh
cp composite.fsh final.fsh
