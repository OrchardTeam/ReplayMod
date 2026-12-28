uniform mat4 u_odsModelviewMat4f;
uniform mat4 u_odsProjectionMat4f;

uniform int leftEye;
uniform int direction;

const float eyeDistance = 0.14;

vec4 odsDistort(vec4 position) {
    // Distort for ODS
    //  O := The origin
    //  P := The current vertex/point
    //  T := Point of tangency with the tangent going through P
    // Distance between P and O
    float distPO = sqrt(position.x * position.x + position.z * position.z);
    float distTO = eyeDistance * 0.5;
    // Angle between PO and PT
    float angP = acos(min(distTO / distPO, 1.0));
    // Angle between PO and TO (angle at the origin)
    float angO = 90.0 - angP;
    if (leftEye == 0) {
        angO = -angO;
    }
    // The angel of OP within the circle, that is between OP and O(0,1)
    float angOP = atan(position.x, position.z);
    // The angle of OT within the circle, that is between OT and O(0,1)
    float angOT = angO + angOP;
    // Calculate the vector between O and T and finally move the vertex by that vector
    position -= vec4(distTO * sin(angOT), 0.0, distTO * cos(angOT), 0.0);

    // Rotate for different cubic views
    float z;
    if (direction == 0) { // LEFT
            z = position.z;
            position.z = position.x;
            position.x = -z;
    } else if (direction == 1) { // RIGHT
            z = position.z;
            position.z = -position.x;
            position.x = z;
    } else if (direction == 2) { // FRONT
            // No changes required
    } else if (direction == 3) { // BACK
            position.x = -position.x;
            position.z = -position.z;
    } else if (direction == 4) { // TOP
            z = position.z;
            position.z = -position.y;
            position.y = z;
    } else if (direction == 5) { // BOTTOM
            z = position.z;
            position.z = position.y;
            position.y = -z;
    }
    return position;
}

