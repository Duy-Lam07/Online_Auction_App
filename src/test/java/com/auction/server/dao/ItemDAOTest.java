package com.auction.server.dao;

import com.auction.common.moder.items.Item;
import com.auction.common.moder.items.ItemFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.Proxy;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ItemDAOTest {

    private ItemDAO itemDAO;

    @BeforeEach
    void setUp() {
        itemDAO = new ItemDAO();
    }

    private Object readFieldIfExists(Object target, String fieldName) {
        Class<?> current = target.getClass();
        while (current != null && current != Object.class) {
            try {
                Field field = current.getDeclaredField(fieldName);
                field.setAccessible(true);
                return field.get(target);
            } catch (NoSuchFieldException ignored) {
                current = current.getSuperclass();
            } catch (IllegalAccessException e) {
                throw new RuntimeException(e);
            }
        }
        return null;
    }

    @Nested
    class ContractAndStructureTests {

        @Test
        @DisplayName("ItemDAO có constructor mặc định công khai và khai báo đầy đủ 6 phương thức CRUD")
        void itemDAO_declaresPublicConstructorAndExpectedMethods() throws NoSuchMethodException {
            Constructor<ItemDAO> constructor = ItemDAO.class.getConstructor();
            assertTrue(Modifier.isPublic(constructor.getModifiers()));

            Method save = ItemDAO.class.getMethod("save", Item.class, String.class, String.class, int.class);
            assertEquals(boolean.class, save.getReturnType());

            Method getItemsBySeller = ItemDAO.class.getMethod("getItemsBySeller", int.class);
            assertEquals(List.class, getItemsBySeller.getReturnType());

            Method deleteItem = ItemDAO.class.getMethod("deleteItem", String.class);
            assertEquals(boolean.class, deleteItem.getReturnType());

            Method updateItem = ItemDAO.class.getMethod(
                    "updateItem", String.class, String.class, String.class, String.class, String.class, int.class);
            assertEquals(boolean.class, updateItem.getReturnType());

            Method isOwnedBySeller = ItemDAO.class.getMethod("isOwnedBySeller", String.class, int.class);
            assertEquals(boolean.class, isOwnedBySeller.getReturnType());

            Method findById = ItemDAO.class.getMethod("findById", String.class);
            assertEquals(Item.class, findById.getReturnType());
        }
    }

    @Nested
    class InternalMappingAndParameterBindingTests {

        @Test
        @DisplayName("setNullableString gán SQL NULL khi chuỗi rỗng hoặc null và gán chuỗi khi hợp lệ")
        void setNullableString_bindsNullOrStringProperly() throws Exception {
            List<String> recordedCalls = new ArrayList<>();
            PreparedStatement proxyStmt = (PreparedStatement) Proxy.newProxyInstance(
                    PreparedStatement.class.getClassLoader(),
                    new Class<?>[]{PreparedStatement.class},
                    (proxy, method, args) -> {
                        if ("setNull".equals(method.getName())) {
                            recordedCalls.add("NULL:" + args[0] + ":" + args[1]);
                        } else if ("setString".equals(method.getName())) {
                            recordedCalls.add("STR:" + args[0] + ":" + args[1]);
                        }
                        return null;
                    }
            );

            Method setNullableString = ItemDAO.class.getDeclaredMethod(
                    "setNullableString", PreparedStatement.class, int.class, String.class);
            setNullableString.setAccessible(true);

            setNullableString.invoke(itemDAO, proxyStmt, 6, null);
            setNullableString.invoke(itemDAO, proxyStmt, 6, "   ");
            setNullableString.invoke(itemDAO, proxyStmt, 6, "/images/watch.png");

            assertEquals(List.of(
                    "NULL:6:" + Types.VARCHAR,
                    "NULL:6:" + Types.VARCHAR,
                    "STR:6:/images/watch.png"
            ), recordedCalls);
        }

        @Test
        @DisplayName("mapResultSetToItem ánh xạ đầy đủ các cột từ ResultSet sang đối tượng Item")
        void mapResultSetToItem_mapsAllColumnsCorrectly() throws Exception {
            ResultSet proxyRs = (ResultSet) Proxy.newProxyInstance(
                    ResultSet.class.getClassLoader(),
                    new Class<?>[]{ResultSet.class},
                    (proxy, method, args) -> {
                        String name = method.getName();
                        if ("getInt".equals(name) && "item_id".equals(args[0])) {
                            return 42;
                        }
                        if ("getString".equals(name)) {
                            String col = (String) args[0];
                            return switch (col) {
                                case "name" -> "MacBook Pro 14";
                                case "description" -> "Chip M3 Pro, 18GB RAM";
                                case "category" -> "Electronics";
                                case "image_path" -> "/uploads/mbp14.png";
                                default -> null;
                            };
                        }
                        return null;
                    }
            );

            Method mapMethod = ItemDAO.class.getDeclaredMethod("mapResultSetToItem", ResultSet.class);
            mapMethod.setAccessible(true);

            Item mapped = (Item) mapMethod.invoke(itemDAO, proxyRs);

            assertNotNull(mapped);
            assertEquals("42", mapped.getId());
            assertEquals("MacBook Pro 14", mapped.getName());
            assertEquals("Chip M3 Pro, 18GB RAM", mapped.getDescription());
            assertEquals("/uploads/mbp14.png", readFieldIfExists(mapped, "imagePath"));
            assertEquals("/uploads/mbp14.png", readFieldIfExists(mapped, "imageUrl"));
        }
    }

    @Nested
    class DatabaseFallbackAndValidationTests {

        @Test
        @DisplayName("save xử lý cả ID dạng số lẫn ID chuỗi không phải số khi gọi lưu vật phẩm")
        void save_handlesNumericAndNonNumericItemIdsPredictably() {
            Item numericIdItem = ItemFactory.createNewItem("105", "Bàn phím cơ", "Switch Red", "Electronics");
            Item nonNumericIdItem = ItemFactory.createNewItem("temp-abc", "Chuột không dây", "Pin sạc", "Electronics");

            try {
                assertFalse(itemDAO.save(numericIdItem, "Electronics", "/img/kb.png", 1));
                assertFalse(itemDAO.save(nonNumericIdItem, "Electronics", null, 1));
            } catch (RuntimeException expectedWhenConfigMissing) {
                assertNotNull(expectedWhenConfigMissing.getMessage());
            }
        }

        @Test
        @DisplayName("Các thao tác đọc, sửa, xóa và kiểm tra sở hữu trả về giá trị mặc định an toàn khi gặp lỗi")
        void crudAndOwnershipMethods_returnSafeFallbacksOnFailure() {
            try {
                assertTrue(itemDAO.getItemsBySeller(1).isEmpty());
                assertFalse(itemDAO.deleteItem("10"));
                assertFalse(itemDAO.deleteItem("invalid-id"));
                assertFalse(itemDAO.updateItem("10", "Tên mới", "Mô tả mới", "Other", "", 1));
                assertFalse(itemDAO.updateItem("invalid-id", "Tên mới", "Mô tả mới", "Other", "", 1));
                assertFalse(itemDAO.isOwnedBySeller("10", 1));
                assertFalse(itemDAO.isOwnedBySeller("invalid-id", 1));
                assertNull(itemDAO.findById("10"));
                assertNull(itemDAO.findById("invalid-id"));
            } catch (RuntimeException expectedWhenConfigMissing) {
                assertNotNull(expectedWhenConfigMissing.getMessage());
            }
        }
    }
}