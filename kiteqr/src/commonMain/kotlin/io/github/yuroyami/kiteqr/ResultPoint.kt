/*
 * Copyright 2007 ZXing authors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
// Ported to Kotlin for KiteQR from ZXing core/.../ResultPoint.java (Apache-2.0).

package io.github.yuroyami.kiteqr

import io.github.yuroyami.kiteqr.common.detector.MathUtils

/**
 * Encapsulates a point of interest in an image containing a barcode. Typically, this
 * would be the location of a finder pattern or the corner of the barcode, for example.
 *
 * @author Sean Owen
 */
open class ResultPoint(private val x: Float, private val y: Float) {

    fun getX(): Float = x

    fun getY(): Float = y

    override fun equals(other: Any?): Boolean {
        if (other is ResultPoint) {
            return x == other.x && y == other.y
        }
        return false
    }

    override fun hashCode(): Int = 31 * x.toBits() + y.toBits()

    override fun toString(): String = "($x,$y)"

    companion object {

        /**
         * Orders an array of three ResultPoints in an order [A,B,C] such that AB is less than AC
         * and BC is less than AC, and the angle between BC and BA is less than 180 degrees.
         *
         * @param patterns array of three [ResultPoint] to order
         */
        fun orderBestPatterns(patterns: Array<ResultPoint>) {

            // Find distances between pattern centers
            val zeroOneDistance = distance(patterns[0], patterns[1])
            val oneTwoDistance = distance(patterns[1], patterns[2])
            val zeroTwoDistance = distance(patterns[0], patterns[2])

            var pointA: ResultPoint
            val pointB: ResultPoint
            var pointC: ResultPoint
            // Assume one closest to other two is B; A and C will just be guesses at first
            if (oneTwoDistance >= zeroOneDistance && oneTwoDistance >= zeroTwoDistance) {
                pointB = patterns[0]
                pointA = patterns[1]
                pointC = patterns[2]
            } else if (zeroTwoDistance >= oneTwoDistance && zeroTwoDistance >= zeroOneDistance) {
                pointB = patterns[1]
                pointA = patterns[0]
                pointC = patterns[2]
            } else {
                pointB = patterns[2]
                pointA = patterns[0]
                pointC = patterns[1]
            }

            // Use cross product to figure out whether A and C are correct or flipped.
            // This asks whether BC x BA has a positive z component, which is the arrangement
            // we want for A, B, C. If it's negative, then we've got it flipped around and
            // should swap A and C.
            if (crossProductZ(pointA, pointB, pointC) < 0.0f) {
                val temp = pointA
                pointA = pointC
                pointC = temp
            }

            patterns[0] = pointA
            patterns[1] = pointB
            patterns[2] = pointC
        }

        /**
         * @param pattern1 first pattern
         * @param pattern2 second pattern
         * @return distance between two points
         */
        fun distance(pattern1: ResultPoint, pattern2: ResultPoint): Float =
            MathUtils.distance(pattern1.x, pattern1.y, pattern2.x, pattern2.y)

        /**
         * Returns the z component of the cross product between vectors BC and BA.
         */
        private fun crossProductZ(
            pointA: ResultPoint,
            pointB: ResultPoint,
            pointC: ResultPoint
        ): Float {
            val bX = pointB.x
            val bY = pointB.y
            return ((pointC.x - bX) * (pointA.y - bY)) - ((pointC.y - bY) * (pointA.x - bX))
        }
    }
}
