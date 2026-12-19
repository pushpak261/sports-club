import React, { useState, useRef } from "react";
import { useNavigate } from "react-router-dom";
import ApiService from "../../service/ApiService";
import { useCart } from "../context/CartContext";
import '../../style/cartPage.css';

const CartPage = () => {
    const { cart, dispatch } = useCart();
    const [message, setMessage] = useState(null);
    const [submitting, setSubmitting] = useState(false);
    const inFlight = useRef(false);
    const navigate = useNavigate();

    const incrementItem = (product) => {
        dispatch({ type: 'INCREMENT_ITEM', payload: product });
    };

    const decrementItem = (product) => {
        const cartItem = cart.find(item => item.id === product.id);
        if (cartItem && cartItem.quantity > 1) {
            dispatch({ type: 'DECREMENT_ITEM', payload: product });
        } else {
            dispatch({ type: 'REMOVE_ITEM', payload: product });
        }
    };

    const totalPrice = cart.reduce((total, item) => total + item.price * item.quantity, 0);

    const handleCheckout = async () => {
        if (inFlight.current) return;
        const confirmPlaceOrder = window.confirm("Do you want to place the order?");
        if (!confirmPlaceOrder) {
            return;
        }

        const orderItems = cart.map(item => ({
            productId: item.id,
            quantity: item.quantity
        }));

        const orderRequest = {
            totalPrice,
            items: orderItems,
            paymentMethod: "cod",
        };

        inFlight.current = true;
        setSubmitting(true);
        try {
            const fingerprint = JSON.stringify(orderItems.map(({productId, quantity}) => [productId, quantity])
                .sort((a, b) => a[0] - b[0]));
            let attempt;
            try { attempt = JSON.parse(sessionStorage.getItem("sportshub.checkout")); } catch { /* invalid old value */ }
            if (!attempt || attempt.fingerprint !== fingerprint) {
                attempt = { fingerprint, key: crypto.randomUUID() };
                sessionStorage.setItem("sportshub.checkout", JSON.stringify(attempt));
            }
            const response = await ApiService.createOrder(orderRequest, attempt.key);
            setMessage(response.message);
            if (response.status === 200) {
                sessionStorage.removeItem('sportshub.checkout');
                dispatch({ type: 'CLEAR_CART' });
                navigate("/order-confirmation");
            }
        } catch (error) {
            setMessage(error.response?.data?.message || error.message || 'Failed to place an order');
        } finally {
            inFlight.current = false;
            setSubmitting(false);
        }
    };

    return (
        <div className="cart-page">
            <h1>Cart</h1>
            {message && <p className="response-message">{message}</p>}

            {cart.length === 0 ? (
                <p>Your cart is empty</p>
            ) : (
                <div>
                    <ul>
                        {cart.map(item => (
                            <li key={item.id} className="cart-item">
                                <img src={item.imageUrl} alt={item.name} />
                                <div className="cart-item-details">
                                    <h2>{item.name}</h2>
                                    <p>{item.description}</p>
                                    <span>${item.price.toFixed(2)}</span>
                                </div>
                                <div className="quantity-controls">
                                    <button disabled={submitting} onClick={() => decrementItem(item)}>-</button>
                                    <span>{item.quantity}</span>
                                    <button disabled={submitting} onClick={() => incrementItem(item)}>+</button>
                                </div>
                            </li>
                        ))}
                    </ul>
                    <h2>Total: ${totalPrice.toFixed(2)}</h2>

                    <div className="payment-options">
                        <p>Cash on delivery. No online payment is collected.</p>
                        <button className="checkout-button" disabled={submitting} onClick={handleCheckout}>
                            {submitting ? "Placing order..." : "Place order"}
                        </button>
                    </div>
                </div>
            )}
        </div>
    );
};

export default CartPage;
