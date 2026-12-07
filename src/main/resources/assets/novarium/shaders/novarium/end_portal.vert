#version 460

uniform mat4 uMVP;
uniform vec3 uBlockPos;
uniform vec4 uParams;
uniform int uFaceMask;

out vec3 vWorldPos;
out vec3 vNormal;

void main() {
    int faceIdx = gl_VertexID / 6;
    if (faceIdx < 0 || faceIdx >= 6 || ((uFaceMask >> faceIdx) & 1) == 0) {
        gl_Position = vec4(0.0, 0.0, 2.0, 1.0);
        vWorldPos = uBlockPos;
        vNormal = vec3(0.0, 1.0, 0.0);
        return;
    }

    const int QUAD_IDX[6] = int[6](0, 1, 2, 0, 2, 3);
    int vIdx = QUAD_IDX[gl_VertexID % 6];

    float y0 = uParams.x;
    float y1 = uParams.y;

    vec3 localPos = vec3(0.0);
    vec3 faceNormal = vec3(0.0, 1.0, 0.0);

    if (faceIdx == 0) {
        // Direction.UP
        faceNormal = vec3(0.0, 1.0, 0.0);
        if (vIdx == 0) localPos = vec3(0.0, y1, 1.0);
        else if (vIdx == 1) localPos = vec3(1.0, y1, 1.0);
        else if (vIdx == 2) localPos = vec3(1.0, y1, 0.0);
        else localPos = vec3(0.0, y1, 0.0);
    } else if (faceIdx == 1) {
        // Direction.DOWN
        faceNormal = vec3(0.0, -1.0, 0.0);
        if (vIdx == 0) localPos = vec3(0.0, y0, 0.0);
        else if (vIdx == 1) localPos = vec3(1.0, y0, 0.0);
        else if (vIdx == 2) localPos = vec3(1.0, y0, 1.0);
        else localPos = vec3(0.0, y0, 1.0);
    } else if (faceIdx == 2) {
        // Direction.NORTH (-Z)
        faceNormal = vec3(0.0, 0.0, -1.0);
        if (vIdx == 0) localPos = vec3(0.0, y1, 0.0);
        else if (vIdx == 1) localPos = vec3(1.0, y1, 0.0);
        else if (vIdx == 2) localPos = vec3(1.0, y0, 0.0);
        else localPos = vec3(0.0, y0, 0.0);
    } else if (faceIdx == 3) {
        // Direction.SOUTH (+Z)
        faceNormal = vec3(0.0, 0.0, 1.0);
        if (vIdx == 0) localPos = vec3(0.0, y0, 1.0);
        else if (vIdx == 1) localPos = vec3(1.0, y0, 1.0);
        else if (vIdx == 2) localPos = vec3(1.0, y1, 1.0);
        else localPos = vec3(0.0, y1, 1.0);
    } else if (faceIdx == 4) {
        // Direction.EAST (+X)
        faceNormal = vec3(1.0, 0.0, 0.0);
        if (vIdx == 0) localPos = vec3(1.0, y0, 1.0);
        else if (vIdx == 1) localPos = vec3(1.0, y0, 0.0);
        else if (vIdx == 2) localPos = vec3(1.0, y1, 0.0);
        else localPos = vec3(1.0, y1, 1.0);
    } else {
        // Direction.WEST (-X)
        faceNormal = vec3(-1.0, 0.0, 0.0);
        if (vIdx == 0) localPos = vec3(0.0, y0, 0.0);
        else if (vIdx == 1) localPos = vec3(0.0, y0, 1.0);
        else if (vIdx == 2) localPos = vec3(0.0, y1, 1.0);
        else localPos = vec3(0.0, y1, 0.0);
    }

    vWorldPos = uBlockPos + localPos;
    vNormal = faceNormal;
    gl_Position = uMVP * vec4(localPos, 1.0);
}
