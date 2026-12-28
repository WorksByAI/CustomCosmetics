// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.avatar;

import com.customcosmetics.compatibility.NativeFileDialogs;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Random;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class AvatarImagesTest {
    @Test void centerPanZoomAndRotateKeepTheSquareInsideTheSource() throws Exception {
        var image = new BufferedImage(600,300,BufferedImage.TYPE_INT_ARGB);
        for (int y=0; y<300; y++) for (int x=0; x<600; x++) image.setRGB(x,y,x<300?0xffff0000:0xff0000ff);
        var center = AvatarImages.Crop.centered(image);
        assertEquals(new AvatarImages.Crop(150,0,300),center);
        var right = center.move(image,2000,-300);
        assertEquals(new AvatarImages.Crop(300,0,300),right);
        assertEquals(new AvatarImages.Crop(450,150,150),right.zoom(image,.5,1,1));
        assertEquals(16,right.zoom(image,0,.5,.5).side());
        var rotated = AvatarImages.rotate(image);
        assertEquals(300,rotated.getWidth());
        assertEquals(600,rotated.getHeight());
        assertEquals(0xffff0000,rotated.getRGB(10,20));
        assertEquals(0xff0000ff,rotated.getRGB(10,570));
        var bytes = AvatarImages.crop(image,right);
        var decoded = AvatarImages.decode(bytes,true);
        assertEquals(256,decoded.getWidth());
        assertEquals(256,decoded.getHeight());
        for (int y=0; y<256; y++) for (int x=0; x<256; x++) assertEquals(0xff0000ff,decoded.getRGB(x,y));
        assertThrows(IOException.class,() -> AvatarImages.crop(image,new AvatarImages.Crop(-1,0,5)));
        assertThrows(IOException.class,() -> AvatarImages.crop(image,new AvatarImages.Crop(Integer.MAX_VALUE,1,5)));
    }

    @Test void arbitraryCropSequencesStayBounded() {
        var random = new Random(72);
        for (int[] size : new int[][]{{1,1},{17,1500},{720,1080},{1501,750}}) {
            var image = new BufferedImage(size[0],size[1],BufferedImage.TYPE_INT_RGB);
            var crop = AvatarImages.Crop.centered(image);
            for (int i=0; i<500; i++) {
                crop = crop.zoom(image,random.nextDouble(2.5),random.nextDouble(),random.nextDouble())
                        .move(image,random.nextGaussian()*100,random.nextGaussian()*100);
                assertTrue(crop.side() > 0 && crop.x() >= 0 && crop.y() >= 0);
                assertTrue(crop.x()+crop.side() <= size[0] && crop.y()+crop.side() <= size[1]);
            }
        }
    }

    @Test void boundBytesBeforeDecodingAndStripOriginalMetadata(@TempDir Path dir) throws Exception {
        var file = dir.resolve("portrait.jpg");
        ImageIO.write(new BufferedImage(3200,1800,BufferedImage.TYPE_INT_RGB),"jpeg",file.toFile());
        var bytes = Files.readAllBytes(file);
        assertThrows(IOException.class,() -> AvatarImages.decode(bytes,true));
        Files.writeString(file,"private original",java.nio.file.StandardOpenOption.APPEND);
        var photo = AvatarImages.read(file);
        assertTrue(photo.getWidth() <= 1536);
        var square = AvatarImages.crop(photo,AvatarImages.Crop.centered(photo));
        assertTrue(square.length < AvatarImages.MAX_BYTES);
        assertFalse(new String(square,java.nio.charset.StandardCharsets.ISO_8859_1).contains("private original"));
        var chunks = java.nio.ByteBuffer.wrap(square);
        chunks.position(8);
        while (chunks.hasRemaining()) {
            int size = chunks.getInt();
            String name = new String(square,chunks.position(),4,java.nio.charset.StandardCharsets.US_ASCII);
            assertTrue(java.util.Set.of("IHDR","IDAT","IEND").contains(name),name);
            chunks.position(chunks.position()+8+size);
        }
        Files.write(file,new byte[AvatarImages.MAX_BYTES+1]);
        assertEquals("Image must not exceed 3 MiB.",assertThrows(IOException.class,() -> AvatarImages.read(file)).getMessage());
        assertThrows(IOException.class,() -> AvatarImages.read(dir));
        assertThrows(IOException.class,() -> AvatarImages.decode(new byte[1],false));
        assertArrayEquals(new String[]{"png","jpg","jpeg"},new NativeFileDialogs.Request(false,dir,false,0,"avatar").extensions());
    }
}
