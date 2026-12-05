
package mesh.creator.archimedian;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import math.Mathf;
import math.Vector3f;
import mesh.Face3D;
import mesh.Mesh3D;
import util.MeshTestUtil;

class CuboctahedronCreatorTest {

  private static final float ALLOWED_EDGE_LENGTH_DELTA = 0.0001f;

  private Mesh3D mesh;

  @BeforeEach
  void setup() {
    mesh = new CuboctahedronCreator().create();
  }

  // ---------------------------------------------------------------------------
  // Basic geometry
  // ---------------------------------------------------------------------------

  @Test
  void testVertexCount() {
    assertEquals(12, mesh.getVertexCount());
  }

  @Test
  void testEdgeCount() {
    assertEquals(24, MeshTestUtil.calculateEdgeCount(mesh));
  }

  @Test
  void testFaceCount() {
    assertEquals(14, mesh.getFaceCount());
  }

  @Test
  void testTriangularFaceCount() {
    assertTrue(
        MeshTestUtil.isTriangleCountEquals(mesh, 8),
        "The cuboctahedron should have 8 triangular faces.");
  }

  @Test
  void testQuadFaceCount() {
    assertTrue(
        MeshTestUtil.isQuadCountEquals(mesh, 6),
        "The cuboctahedron should have 6 square faces.");
  }

  @Test
  void testDefaultVertexCoordinates() {
    float[][] expectedVertices = {
      {0, -1, 1},
      {1, 0, 1},
      {0, 1, 1},
      {-1, 0, 1},
      {1, -1, 0},
      {1, 1, 0},
      {-1, 1, 0},
      {-1, -1, 0},
      {0, -1, -1},
      {1, 0, -1},
      {0, 1, -1},
      {-1, 0, -1}
    };

    for (int i = 0; i < expectedVertices.length; i++) {
      Vector3f actual = mesh.getVertexAt(i);
      float[] expected = expectedVertices[i];

      assertEquals(expected[0], actual.x, ALLOWED_EDGE_LENGTH_DELTA,
          "Unexpected X coordinate for vertex " + i);
      assertEquals(expected[1], actual.y, ALLOWED_EDGE_LENGTH_DELTA,
          "Unexpected Y coordinate for vertex " + i);
      assertEquals(expected[2], actual.z, ALLOWED_EDGE_LENGTH_DELTA,
          "Unexpected Z coordinate for vertex " + i);
    }
  }

  // ---------------------------------------------------------------------------
  // Geometric correctness
  // ---------------------------------------------------------------------------

  @Test
  void testDefaultEdgeLength() {
    assertAllEdgesHaveLength(mesh, Mathf.sqrt(2));
  }

  @ParameterizedTest
  @ValueSource(floats = {0.5f, 1.0f, 1.45f, 2.5f, 10.0f})
  void testCustomEdgeLength(float expectedEdgeLength) {
    Mesh3D customMesh = new CuboctahedronCreator(expectedEdgeLength).create();

    assertAllEdgesHaveLength(customMesh, expectedEdgeLength);
  }

  @Test
  void testFaceNormalsPointOutwards() {
    assertTrue(
        MeshTestUtil.normalsPointOutwards(mesh),
        "All face normals should point outwards.");
  }

  // ---------------------------------------------------------------------------
  // Topological correctness
  // ---------------------------------------------------------------------------

  @Test
  void testEulerCharacteristic() {
    assertTrue(
        MeshTestUtil.fulfillsEulerCharacteristic(mesh),
        "The cuboctahedron should satisfy the Euler characteristic V - E + F = 2.");
  }

  @Test
  void testManifold() {
    assertTrue(
        MeshTestUtil.isManifold(mesh),
        "The cuboctahedron should be a closed manifold.");
  }

  @Test
  void testNoDuplicateFaces() {
    assertTrue(
        MeshTestUtil.meshHasNoDuplicatedFaces(mesh),
        "The mesh should not contain duplicate faces.");
  }

  @Test
  void testNoDuplicateVertices() {
    assertTrue(
        MeshTestUtil.meshHasNoDuplicatedVertices(mesh),
        "The mesh should not contain duplicate vertices.");
  }

  @Test
  void testNoLooseVertices() {
    assertTrue(
        MeshTestUtil.meshHasNoLooseVertices(mesh),
        "All vertices should belong to at least one face.");
  }

  // ---------------------------------------------------------------------------
  // Mesh creation
  // ---------------------------------------------------------------------------

  @Test
  void testCreateReturnsNewMeshInstance() {
    Mesh3D first = new CuboctahedronCreator().create();
    Mesh3D second = new CuboctahedronCreator().create();

    assertNotSame(first, second, "Each create() call should return a new mesh.");
  }

  // ---------------------------------------------------------------------------
  // Input validation
  // ---------------------------------------------------------------------------

  @ParameterizedTest
  @ValueSource(floats = {0.0f, -0.1f, -5.0f})
  void testNonPositiveEdgeLengthThrowsException(float invalidEdgeLength) {
    assertThrows(
        IllegalArgumentException.class,
        () -> new CuboctahedronCreator(invalidEdgeLength),
        "Expected IllegalArgumentException for edge length " + invalidEdgeLength);
  }

  @ParameterizedTest
  @MethodSource("nonFiniteEdgeLengths")
  void testNonFiniteEdgeLengthThrowsException(float invalidEdgeLength) {
    assertThrows(
        IllegalArgumentException.class,
        () -> new CuboctahedronCreator(invalidEdgeLength),
        "Expected IllegalArgumentException for edge length " + invalidEdgeLength);
  }

  private static Stream<Float> nonFiniteEdgeLengths() {
    return Stream.of(
        Float.NaN,
        Float.POSITIVE_INFINITY,
        Float.NEGATIVE_INFINITY);
  }

  // ---------------------------------------------------------------------------
  // Test utilities
  // ---------------------------------------------------------------------------

  /**
   * Asserts that every edge in the mesh has the expected length.
   *
   * @param mesh the mesh whose edge lengths are checked
   * @param expectedLength the expected length of every edge
   */
  private void assertAllEdgesHaveLength(Mesh3D mesh, float expectedLength) {
    for (int i = 0; i < mesh.getFaceCount(); i++) {
      Face3D face = mesh.getFaceAt(i);

      for (int j = 0; j < face.getVertexCount(); j++) {
        Vector3f start = mesh.getVertexAt(face.getIndexAt(j));
        Vector3f end =
            mesh.getVertexAt(face.getIndexAt((j + 1) % face.getVertexCount()));

        float actualEdgeLength = start.subtract(end).length();

        assertEquals(
            expectedLength,
            actualEdgeLength,
            ALLOWED_EDGE_LENGTH_DELTA,
            "Unexpected edge length in face " + i + ", edge " + j);
      }
    }
  }
}
